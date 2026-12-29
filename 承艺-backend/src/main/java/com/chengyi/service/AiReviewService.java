package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.ai.AiException;
import com.chengyi.ai.AiProperties;
import com.chengyi.ai.AiProvider;
import com.chengyi.ai.AiReviewInput;
import com.chengyi.ai.ImageCompressor;
import com.chengyi.ai.ReviewResult;
import com.chengyi.common.BizException;
import com.chengyi.dto.AiTaskVO;
import com.chengyi.dto.PageResult;
import com.chengyi.entity.AiTask;
import com.chengyi.entity.Archive;
import com.chengyi.entity.ArchiveStep;
import com.chengyi.entity.FileAsset;
import com.chengyi.entity.Work;
import com.chengyi.mapper.AiTaskMapper;
import com.chengyi.mapper.ArchiveMapper;
import com.chengyi.mapper.ArchiveStepMapper;
import com.chengyi.mapper.WorkMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Collectors;

/** AI 点评任务：创建后立即返回，模型只在 aiExecutor 中执行。 */
@Slf4j
@Service
public class AiReviewService {

    private static final int MAX_RETRY = 2;
    private static final long IDEMPOTENT_WINDOW_MINUTES = 10;
    private static final int PROMPT_VERSION = 5;

    private final AiTaskMapper aiTaskMapper;
    private final WorkMapper workMapper;
    private final ArchiveMapper archiveMapper;
    private final ArchiveStepMapper stepMapper;
    private final StorageService storageService;
    private final AiProvider aiProvider;
    private final AiProperties aiProperties;
    private final AiTaskManager taskManager;

    public AiReviewService(AiTaskMapper aiTaskMapper, WorkMapper workMapper,
                           ArchiveMapper archiveMapper, ArchiveStepMapper stepMapper,
                           StorageService storageService, AiProvider aiProvider,
                           AiProperties aiProperties, AiTaskManager taskManager) {
        this.aiTaskMapper = aiTaskMapper;
        this.workMapper = workMapper;
        this.archiveMapper = archiveMapper;
        this.stepMapper = stepMapper;
        this.storageService = storageService;
        this.aiProvider = aiProvider;
        this.aiProperties = aiProperties;
        this.taskManager = taskManager;
    }

    public Long start(Long userId, Long workId) {
        Work work = workMapper.selectById(workId);
        if (work == null) {
            throw new BizException(404, "作品不存在");
        }
        if (!userId.equals(work.getUserId())) {
            throw new BizException(403, "只能点评自己的作品");
        }
        FileAsset asset = storageService.get(work.getImageFileId());
        Archive archive = work.getArchiveId() == null ? null : archiveMapper.selectById(work.getArchiveId());

        String idempotencyKey = "review:" + userId + ":" + workId + ":v" + PROMPT_VERSION + ":"
                + (System.currentTimeMillis() / (IDEMPOTENT_WINDOW_MINUTES * 60_000L));
        AiTask task = new AiTask();
        task.setUserId(userId);
        task.setWorkId(workId);
        task.setArchiveId(archive == null ? null : archive.getId());
        task.setCraftType(archive == null ? null : archive.getCraftType());
        task.setInputSha256(asset.getSha256());
        task.setTaskType("REVIEW");
        task.setProvider(aiProvider.name());
        task.setModel(aiProperties.getModel());
        task.setInputUrl(work.getImageUrl());
        task.setPromptVersion(PROMPT_VERSION);
        task.setRequestJson(taskManager.json(new ReviewRequest(workId, null)));
        return taskManager.submit(task, idempotencyKey, this::run);
    }

    public void retry(Long userId, Long taskId) {
        taskManager.retry(userId, taskId, this::run);
    }

    private void run(Long taskId) {
        AiTask task = null;
        long startAt = System.currentTimeMillis();
        try {
            task = taskManager.running(taskId);
            Work work = workMapper.selectById(task.getWorkId());
            if (work == null) {
                throw new BizException(404, "关联作品已不存在");
            }
            FileAsset asset = storageService.get(work.getImageFileId());
            Archive archive = task.getArchiveId() == null ? null : archiveMapper.selectById(task.getArchiveId());
            String archiveName = archive == null ? null : archive.getName();
            String craftType = archive == null ? task.getCraftType() : archive.getCraftType();
            String stepTitles = stepTitles(task.getArchiveId());
            String promptContextSha256 = promptContextSha256(archiveName, craftType, stepTitles);
            task.setRequestJson(taskManager.json(new ReviewRequest(task.getWorkId(), promptContextSha256)));

            ReviewResult result = findReplay(asset.getSha256(), task.getArchiveId(), craftType, promptContextSha256);
            String rawText = null;
            Integer tokens = null;
            if (result != null) {
                task.setProvider("replay");
            } else {
                AiReviewInput input = new AiReviewInput(archiveName, craftType, stepTitles,
                        Base64.getEncoder().encodeToString(ImageCompressor.compress(storageService.read(asset))),
                        "image/jpeg");
                AiProvider.AiReviewOutput output = null;
                AiException lastError = null;
                for (int attempt = 0; attempt <= MAX_RETRY; attempt++) {
                    try {
                        output = aiProvider.review(input);
                        task.setRetryCount(attempt);
                        break;
                    } catch (AiException ex) {
                        lastError = ex;
                        task.setRetryCount(attempt);
                        log.warn("AI 点评任务 {} 第 {} 次调用失败：{}", taskId, attempt + 1, ex.getMessage());
                    }
                }
                if (output == null) {
                    throw lastError == null ? new AiException("模型调用失败") : lastError;
                }
                result = output.result();
                rawText = output.rawText();
                tokens = output.tokens();
            }

            task.setDurationMs((int) (System.currentTimeMillis() - startAt));
            taskManager.completeSuccess(task, taskManager.json(result), rawText, tokens);
            try {
                workMapper.update(null, Wrappers.<Work>lambdaUpdate()
                        .eq(Work::getId, work.getId())
                        .set(Work::getAiScore, result.score())
                        .set(Work::getAiAdvice, truncate(String.join("；", result.suggestions()), 500))
                        .set(Work::getAiTaskId, taskId)
                        .set(Work::getUpdatedAt, LocalDateTime.now()));
            } catch (RuntimeException ex) {
                // 作品摘要更新失败不回滚已成功的模型结果与配额结算。
                log.error("AI 点评任务 {} 成功，但作品摘要更新失败", taskId, ex);
            }
        } catch (Exception ex) {
            log.error("AI 点评任务 {} 失败", taskId, ex);
            if (task != null) {
                task.setDurationMs((int) (System.currentTimeMillis() - startAt));
            }
            taskManager.completeFailure(taskId, task, ex, true);
        }
    }

    /** 回放必须匹配输入、提示词版本及规范化后的完整档案/工序上下文。 */
    private ReviewResult findReplay(String sha256, Long archiveId, String craftType, String promptContextSha256) {
        List<AiTask> candidates = aiTaskMapper.selectList(Wrappers.<AiTask>lambdaQuery()
                .eq(AiTask::getTaskType, "REVIEW")
                .eq(AiTask::getStatus, AiTaskManager.SUCCESS)
                .eq(AiTask::getPromptVersion, PROMPT_VERSION)
                .eq(AiTask::getInputSha256, sha256)
                .eq(archiveId != null, AiTask::getArchiveId, archiveId)
                .isNull(archiveId == null, AiTask::getArchiveId)
                .eq(craftType != null, AiTask::getCraftType, craftType)
                .isNull(craftType == null, AiTask::getCraftType)
                .isNotNull(AiTask::getResultJson)
                .orderByDesc(AiTask::getId));
        for (AiTask replay : candidates) {
            try {
                ReviewRequest request = taskManager.readJson(replay.getRequestJson(), ReviewRequest.class);
                if (!promptContextSha256.equals(request.promptContextSha256())) {
                    continue;
                }
                return taskManager.readJson(replay.getResultJson(), ReviewResult.class);
            } catch (Exception ex) {
                // 历史记录没有上下文摘要或内容损坏时不得回放，继续查找其他候选。
            }
        }
        return null;
    }

    private String promptContextSha256(String archiveName, String craftType, String stepTitles) {
        String canonical = taskManager.json(new ReviewPromptContext(
                normalizeContext(archiveName), normalizeContext(craftType), normalizeContext(stepTitles)));
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("当前 JDK 不支持 SHA-256", ex);
        }
    }

    private String normalizeContext(String value) {
        if (value == null) {
            return null;
        }
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKC)
                .replaceAll("\\s+", " ").trim();
        return normalized.isEmpty() ? null : normalized;
    }

    private String stepTitles(Long archiveId) {
        if (archiveId == null) {
            return null;
        }
        return stepMapper.selectList(Wrappers.<ArchiveStep>lambdaQuery()
                        .eq(ArchiveStep::getArchiveId, archiveId)
                        .orderByAsc(ArchiveStep::getSeq))
                .stream().map(ArchiveStep::getTitle).collect(Collectors.joining(" → "));
    }

    public AiTaskVO getTask(Long taskId, Long userId, boolean admin) {
        return taskManager.getTask(taskId, userId, admin);
    }

    public PageResult<AiTaskVO> mine(Long userId, int page, int size, Long workId) {
        return taskManager.mine(userId, page, size, workId, null);
    }

    public PageResult<AiTaskVO> mine(Long userId, int page, int size, Long workId, String taskType) {
        return taskManager.mine(userId, page, size, workId, taskType);
    }

    public PageResult<AiTaskVO> adminPage(String status, int page, int size) {
        return taskManager.adminPage(status, page, size);
    }

    private String truncate(String text, int max) {
        if (text == null) {
            return null;
        }
        return text.length() <= max ? text : text.substring(0, max);
    }

    private record ReviewRequest(Long workId, String promptContextSha256) {
    }

    private record ReviewPromptContext(String archiveName, String craftType, String stepTitles) {
    }
}
