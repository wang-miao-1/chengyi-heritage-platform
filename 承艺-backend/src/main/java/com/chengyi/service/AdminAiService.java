package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chengyi.dto.AdminAiTaskVO;
import com.chengyi.dto.AiQuotaVO;
import com.chengyi.dto.PageResult;
import com.chengyi.entity.AiTask;
import com.chengyi.mapper.AiTaskMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AdminAiService {

    private final AiQuotaConfigService quotaConfigService;
    private final AiTaskMapper taskMapper;

    public AdminAiService(AiQuotaConfigService quotaConfigService, AiTaskMapper taskMapper) {
        this.quotaConfigService = quotaConfigService;
        this.taskMapper = taskMapper;
    }

    public AiQuotaVO getQuota() {
        return quotaConfigService.getQuota();
    }

    public AiQuotaVO updateQuota(Integer dailyQuota) {
        return quotaConfigService.updateDailyQuota(dailyQuota);
    }

    public PageResult<AdminAiTaskVO> tasks(Long userId, String taskType, String status,
                                           int page, int size) {
        String normalizedTaskType = trim(taskType);
        String normalizedStatus = trim(status);
        Page<AiTask> pager = new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 100));
        Page<AiTask> result = taskMapper.selectPage(pager, Wrappers.<AiTask>lambdaQuery()
                .select(AiTask::getId, AiTask::getUserId, AiTask::getWorkId, AiTask::getTaskType,
                        AiTask::getProvider, AiTask::getModel, AiTask::getStatus, AiTask::getErrorMsg,
                        AiTask::getDurationMs, AiTask::getTokens, AiTask::getRetryCount,
                        AiTask::getQuotaState, AiTask::getCreatedAt, AiTask::getFinishedAt)
                .eq(userId != null, AiTask::getUserId, userId)
                .eq(normalizedTaskType != null, AiTask::getTaskType, normalizedTaskType)
                .eq(normalizedStatus != null, AiTask::getStatus, normalizedStatus)
                .orderByDesc(AiTask::getId));
        List<AdminAiTaskVO> records = result.getRecords().stream().map(this::toVO).toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    private AdminAiTaskVO toVO(AiTask task) {
        return new AdminAiTaskVO(task.getId(), task.getUserId(), task.getWorkId(), task.getTaskType(),
                task.getProvider(), task.getModel(), task.getStatus(), task.getErrorMsg(),
                task.getDurationMs(), task.getTokens(), task.getRetryCount(), task.getQuotaState(),
                task.getCreatedAt(), task.getFinishedAt());
    }

    private String trim(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
