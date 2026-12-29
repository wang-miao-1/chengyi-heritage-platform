package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chengyi.common.BizException;
import com.chengyi.dto.AiTaskVO;
import com.chengyi.dto.PageResult;
import com.chengyi.entity.AiTask;
import com.chengyi.mapper.AiTaskMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** AI 任务生命周期：原子配额、唯一幂等、异步派发、历史与重试。 */
@Slf4j
@Service
public class AiTaskManager {

    public static final String PENDING = "PENDING";
    public static final String RUNNING = "RUNNING";
    public static final String SUCCESS = "SUCCESS";
    public static final String FAILED = "FAILED";

    private final AiTaskMapper taskMapper;
    private final AiQuotaConfigService quotaConfigService;
    private final ObjectMapper objectMapper;
    private final Executor executor;

    @Value("${app.ai.task-timeout-seconds:1800}")
    private long taskTimeoutSeconds = 1800;

    public AiTaskManager(AiTaskMapper taskMapper, AiQuotaConfigService quotaConfigService,
                         ObjectMapper objectMapper, @Qualifier("aiExecutor") Executor executor) {
        this.taskMapper = taskMapper;
        this.quotaConfigService = quotaConfigService;
        this.objectMapper = objectMapper;
        this.executor = executor;
    }

    public Long submit(AiTask task, String idempotencyKey, Consumer<Long> runner) {
        if (idempotencyKey != null) {
            AiTask existing = findIdempotent(idempotencyKey);
            if (existing != null) {
                return existing.getId();
            }
        }

        LocalDate today = LocalDate.now();
        reserve(task.getUserId(), today);
        task.setStatus(PENDING);
        task.setRetryCount(0);
        task.setRetryable(false);
        task.setIdempotencyKey(idempotencyKey);
        task.setQuotaDate(today);
        task.setQuotaState("RESERVED");
        try {
            taskMapper.insert(task);
        } catch (DuplicateKeyException ex) {
            taskMapper.releaseQuota(task.getUserId(), today);
            AiTask existing = idempotencyKey == null ? null : findIdempotent(idempotencyKey);
            if (existing != null) {
                return existing.getId();
            }
            throw new BizException(409, "相同任务正在处理中，请稍后查询任务历史");
        } catch (RuntimeException ex) {
            taskMapper.releaseQuota(task.getUserId(), today);
            throw ex;
        }
        dispatch(task, runner);
        return task.getId();
    }

    public void retry(Long userId, Long taskId, Consumer<Long> runner) {
        AiTask task = ownedTask(taskId, userId);
        if (!FAILED.equals(task.getStatus()) && !"CANCELED".equals(task.getStatus())) {
            throw new BizException(409, "仅失败或已取消的任务可以重试");
        }
        LocalDate today = LocalDate.now();
        reserve(userId, today);
        if (taskMapper.claimRetry(taskId, userId, today) == 0) {
            taskMapper.releaseQuota(userId, today);
            throw new BizException(409, "任务已被重试，请刷新任务状态");
        }
        task.setStatus(PENDING);
        task.setErrorMsg(null);
        task.setResultJson(null);
        task.setOutputText(null);
        task.setDurationMs(null);
        task.setTokens(null);
        task.setFinishedAt(null);
        task.setRetryable(false);
        task.setRetryCount(0);
        task.setQuotaDate(today);
        task.setQuotaState("RESERVED");
        dispatch(task, runner);
    }

    private void dispatch(AiTask task, Consumer<Long> runner) {
        try {
            executor.execute(() -> runner.accept(task.getId()));
        } catch (RuntimeException ex) {
            // AbortPolicy 在此快速返回；不会退回调用者的 HTTP 线程执行模型。
            completeFailure(task, new IllegalStateException("AI 任务队列已满，请稍后重试"), true);
            throw new BizException(429, "AI 任务队列已满，任务已标记为可重试，请稍后在任务历史中重试");
        }
    }

    private void reserve(Long userId, LocalDate date) {
        try {
            taskMapper.ensureQuotaRow(userId, date);
        } catch (DuplicateKeyException ex) {
            // 并发初始化由主键兜底；另一请求已创建当日配额行。
        }
        int quota = quotaConfigService.getEffectiveDailyQuota();
        int affected = taskMapper.reserveQuota(userId, date, quota);
        if (affected == 0) {
            throw new BizException(429, "今日 AI 成功任务额度已用完（每日 "
                    + quota + " 次），失败任务不占额度");
        }
    }

    public AiTask running(Long taskId) {
        AiTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(404, "AI 任务不存在");
        }
        int updated = taskMapper.update(null, Wrappers.<AiTask>lambdaUpdate()
                .eq(AiTask::getId, taskId)
                .eq(AiTask::getStatus, PENDING)
                .set(AiTask::getStatus, RUNNING));
        if (updated == 0) {
            throw new BizException(409, "AI 任务已结束，无需继续执行");
        }
        task.setStatus(RUNNING);
        return task;
    }

    @Transactional
    public void completeSuccess(AiTask task, String resultJson, String outputText, Integer tokens) {
        task.setStatus(SUCCESS);
        task.setResultJson(resultJson);
        task.setOutputText(truncate(outputText == null ? resultJson : outputText, 20000));
        task.setTokens(tokens);
        task.setErrorMsg(null);
        task.setRetryable(false);
        task.setFinishedAt(LocalDateTime.now());
        int updated = taskMapper.update(null, Wrappers.<AiTask>lambdaUpdate()
                .eq(AiTask::getId, task.getId())
                .eq(AiTask::getStatus, RUNNING)
                .set(AiTask::getStatus, SUCCESS)
                .set(AiTask::getResultJson, task.getResultJson())
                .set(AiTask::getOutputText, task.getOutputText())
                .set(AiTask::getTokens, tokens)
                .set(AiTask::getDurationMs, task.getDurationMs())
                .set(AiTask::getRetryCount, task.getRetryCount())
                .set(AiTask::getProvider, task.getProvider())
                .set(AiTask::getRequestJson, task.getRequestJson())
                .set(AiTask::getErrorMsg, null)
                .set(AiTask::getRetryable, false)
                .set(AiTask::getFinishedAt, task.getFinishedAt()));
        if (updated == 0) {
            throw new BizException(409, "AI 任务已结束，不能重复结算");
        }
        settleQuota(task, 1, "CONSUMED");
    }

    @Transactional
    public void completeFailure(AiTask task, Throwable error, boolean retryable) {
        completeFailure(task.getId(), task, error, retryable);
    }

    @Transactional
    public void completeFailure(Long taskId, AiTask task, Throwable error, boolean retryable) {
        AiTask quotaTask = task;
        if (quotaTask == null || quotaTask.getUserId() == null || quotaTask.getQuotaDate() == null) {
            quotaTask = taskMapper.selectById(taskId);
        }
        if (quotaTask == null) {
            return;
        }
        String message = error.getMessage() == null ? "未知错误" : error.getMessage();
        String errorMsg = truncate(message, 450);
        LocalDateTime finishedAt = LocalDateTime.now();
        taskMapper.update(null, Wrappers.<AiTask>lambdaUpdate()
                .eq(AiTask::getId, taskId)
                .in(AiTask::getStatus, PENDING, RUNNING)
                .set(AiTask::getStatus, FAILED)
                .set(AiTask::getErrorMsg, errorMsg)
                .set(AiTask::getRetryable, retryable)
                .set(AiTask::getIdempotencyKey, null)
                .set(AiTask::getFinishedAt, finishedAt)
                .set(AiTask::getDurationMs, task == null ? quotaTask.getDurationMs() : task.getDurationMs())
                .set(AiTask::getRetryCount, quotaTask.getRetryCount())
                .set(AiTask::getProvider, quotaTask.getProvider())
                .set(AiTask::getRequestJson, quotaTask.getRequestJson()));
        settleQuota(quotaTask, 0, "RELEASED");
        if (task != null) {
            task.setStatus(FAILED);
            task.setErrorMsg(errorMsg);
            task.setRetryable(retryable);
            task.setIdempotencyKey(null);
            task.setFinishedAt(finishedAt);
            task.setQuotaState("RELEASED");
        }
    }

    private void settleQuota(AiTask task, int successIncrement, String quotaState) {
        if (taskMapper.markQuotaSettled(task.getId(), quotaState) == 1) {
            taskMapper.settleQuota(task.getUserId(), task.getQuotaDate(), successIncrement);
        }
        task.setQuotaState(quotaState);
    }

    @Scheduled(fixedDelayString = "${app.ai.task-recovery-interval-ms:60000}")
    @Transactional
    public void recoverStaleTasks() {
        LocalDateTime cutoff = LocalDateTime.now().minusSeconds(taskTimeoutSeconds);
        List<AiTask> staleTasks = taskMapper.selectList(Wrappers.<AiTask>lambdaQuery()
                .in(AiTask::getStatus, PENDING, RUNNING)
                .lt(AiTask::getCreatedAt, cutoff)
                .orderByAsc(AiTask::getId)
                .last("limit 100"));
        for (AiTask task : staleTasks) {
            try {
                completeFailure(task, new IllegalStateException("AI 任务执行超时，请重试"), true);
            } catch (RuntimeException ex) {
                log.error("回收超时 AI 任务 {} 失败", task.getId(), ex);
            }
        }
    }

    public AiTask ownedTask(Long taskId, Long userId) {
        AiTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(404, "任务不存在");
        }
        if (!userId.equals(task.getUserId())) {
            throw new BizException(403, "无权操作该任务");
        }
        return task;
    }

    public AiTaskVO getTask(Long taskId, Long userId, boolean admin) {
        AiTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(404, "任务不存在");
        }
        if (!admin && !userId.equals(task.getUserId())) {
            throw new BizException(403, "无权查看该任务");
        }
        return toVO(task);
    }

    public PageResult<AiTaskVO> mine(Long userId, int page, int size, Long workId, String taskType) {
        Page<AiTask> pager = new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 50));
        Page<AiTask> result = taskMapper.selectPage(pager, Wrappers.<AiTask>lambdaQuery()
                .eq(AiTask::getUserId, userId)
                .eq(workId != null, AiTask::getWorkId, workId)
                .eq(taskType != null && !taskType.isBlank(), AiTask::getTaskType, taskType)
                .orderByDesc(AiTask::getId));
        List<AiTaskVO> records = result.getRecords().stream().map(this::toVO).toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    public PageResult<AiTaskVO> adminPage(String status, int page, int size) {
        Page<AiTask> pager = new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 100));
        Page<AiTask> result = taskMapper.selectPage(pager, Wrappers.<AiTask>lambdaQuery()
                .eq(status != null && !status.isBlank(), AiTask::getStatus, status)
                .orderByDesc(AiTask::getId));
        List<AiTaskVO> records = result.getRecords().stream().map(this::toVO).toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    public String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new BizException("AI 任务参数序列化失败");
        }
    }

    public <T> T readJson(String json, Class<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (Exception ex) {
            throw new BizException("AI 任务输入快照已损坏");
        }
    }

    private AiTask findIdempotent(String key) {
        return taskMapper.selectOne(Wrappers.<AiTask>lambdaQuery()
                .eq(AiTask::getIdempotencyKey, key)
                .in(AiTask::getStatus, PENDING, RUNNING, SUCCESS)
                .last("limit 1"));
    }

    private AiTaskVO toVO(AiTask task) {
        JsonNode result = null;
        if (task.getResultJson() != null && !task.getResultJson().isBlank()) {
            try {
                result = objectMapper.readTree(task.getResultJson());
            } catch (Exception ex) {
                log.warn("AI 任务 {} 的结果 JSON 无法解析", task.getId());
            }
        }
        return new AiTaskVO(task.getId(), task.getWorkId(), task.getTaskType(), task.getArchiveId(),
                task.getInputUrl(), task.getStatus(), task.getProvider(), task.getModel(), result,
                task.getErrorMsg(), task.getDurationMs(), task.getTokens(), task.getRetryCount(),
                task.getRetryable(), task.getCreatedAt(), task.getFinishedAt());
    }

    private String truncate(String text, int max) {
        if (text == null) {
            return null;
        }
        return text.length() <= max ? text : text.substring(0, max);
    }
}
