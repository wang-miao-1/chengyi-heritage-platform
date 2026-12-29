package com.chengyi.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chengyi.dto.AdminAiTaskVO;
import com.chengyi.dto.PageResult;
import com.chengyi.entity.AiTask;
import com.chengyi.mapper.AiTaskMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.apache.ibatis.builder.MapperBuilderAssistant;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAiServiceTest {

    @Mock private AiQuotaConfigService quotaConfigService;
    @Mock private AiTaskMapper taskMapper;

    private AdminAiService adminAiService;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), AiTask.class);
        adminAiService = new AdminAiService(quotaConfigService, taskMapper);
    }

    @Test
    void taskLogsArePagedWithBoundedSizeAndExposeOperationalFields() {
        AiTask task = new AiTask();
        task.setId(11L);
        task.setUserId(7L);
        task.setWorkId(3L);
        task.setTaskType("REVIEW");
        task.setProvider("zhipu");
        task.setModel("glm-4v-flash");
        task.setStatus("FAILED");
        task.setErrorMsg("provider timeout");
        task.setDurationMs(1200);
        task.setTokens(80);
        task.setRetryCount(1);
        task.setQuotaState("RELEASED");
        task.setCreatedAt(LocalDateTime.of(2026, 11, 16, 10, 0));
        task.setFinishedAt(LocalDateTime.of(2026, 11, 16, 10, 0, 1));
        when(taskMapper.selectPage(any(), any())).thenAnswer(invocation -> {
            Page<AiTask> pager = invocation.getArgument(0);
            assertEquals(2, pager.getCurrent());
            assertEquals(100, pager.getSize());
            pager.setRecords(List.of(task));
            pager.setTotal(1);
            return pager;
        });

        PageResult<AdminAiTaskVO> result = adminAiService.tasks(
                7L, "REVIEW", "FAILED", 2, 1000);

        assertEquals(1, result.total());
        assertEquals(100, result.size());
        AdminAiTaskVO record = result.records().get(0);
        assertEquals(11L, record.id());
        assertEquals(7L, record.userId());
        assertEquals(3L, record.workId());
        assertEquals("provider timeout", record.errorMsg());
        assertEquals(1200, record.durationMs());
        assertEquals(80, record.tokens());
        assertEquals(1, record.retryCount());
        assertEquals("RELEASED", record.quotaState());
        assertEquals(task.getCreatedAt(), record.createdAt());
        assertEquals(task.getFinishedAt(), record.finishedAt());
    }
}
