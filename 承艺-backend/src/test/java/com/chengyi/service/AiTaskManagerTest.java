package com.chengyi.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.chengyi.common.BizException;
import com.chengyi.entity.AiTask;
import com.chengyi.mapper.AiTaskMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiTaskManagerTest {

    @Mock private AiTaskMapper taskMapper;
    @Mock private AiQuotaConfigService quotaConfigService;
    @Mock private Executor executor;

    private AiTaskManager taskManager;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), AiTask.class);
        taskManager = new AiTaskManager(taskMapper, quotaConfigService, new ObjectMapper(), executor);
    }

    @Test
    void reserveUsesEffectiveQuotaInSqlAndExhaustionMessage() {
        AiTask task = new AiTask();
        task.setUserId(7L);
        when(quotaConfigService.getEffectiveDailyQuota()).thenReturn(9);
        when(taskMapper.reserveQuota(eq(7L), any(LocalDate.class), eq(9))).thenReturn(0);

        BizException error = assertThrows(BizException.class,
                () -> taskManager.submit(task, null, id -> { }));

        assertEquals(429, error.getCode());
        assertTrue(error.getMessage().contains("每日 9 次"));
        verify(taskMapper, never()).insert(any(AiTask.class));
        verify(taskMapper, never()).releaseQuota(any(), any());
    }

    @Test
    void duplicateQuotaRowFromConcurrentInsertIsSafe() {
        AiTask task = task(1L, AiTaskManager.PENDING);
        when(quotaConfigService.getEffectiveDailyQuota()).thenReturn(5);
        when(taskMapper.ensureQuotaRow(eq(7L), any(LocalDate.class)))
                .thenThrow(new DuplicateKeyException("concurrent quota row"));
        when(taskMapper.reserveQuota(eq(7L), any(LocalDate.class), eq(5))).thenReturn(1);

        assertDoesNotThrow(() -> taskManager.submit(task, null, id -> { }));

        verify(taskMapper).insert(task);
    }

    @Test
    void successClaimsReservedStateBeforeConsumingQuota() {
        AiTask task = task(11L, AiTaskManager.RUNNING);
        when(taskMapper.update(isNull(), any())).thenReturn(1);
        when(taskMapper.markQuotaSettled(11L, "CONSUMED")).thenReturn(1);

        taskManager.completeSuccess(task, "{}", null, 12);

        verify(taskMapper).settleQuota(7L, task.getQuotaDate(), 1);
        assertEquals("CONSUMED", task.getQuotaState());
    }

    @Test
    void concurrentlySettledSuccessDoesNotConsumeQuotaTwice() {
        AiTask task = task(12L, AiTaskManager.RUNNING);
        when(taskMapper.update(isNull(), any())).thenReturn(1);
        when(taskMapper.markQuotaSettled(12L, "CONSUMED")).thenReturn(0);

        taskManager.completeSuccess(task, "{}", null, 12);

        verify(taskMapper, never()).settleQuota(anyLong(), any(LocalDate.class), anyInt());
        assertEquals("CONSUMED", task.getQuotaState());
    }

    @Test
    void entryFailureWithoutLoadedTaskFailsByIdAndReleasesQuota() {
        AiTask persisted = task(13L, AiTaskManager.PENDING);
        when(taskMapper.selectById(13L)).thenReturn(persisted);
        when(taskMapper.markQuotaSettled(13L, "RELEASED")).thenReturn(1);

        taskManager.completeFailure(13L, null, new IllegalStateException("database entry failure"), true);

        verify(taskMapper).update(isNull(), any());
        verify(taskMapper).settleQuota(7L, persisted.getQuotaDate(), 0);
    }

    @Test
    void rejectedAsyncDispatchReleasesReservedQuota() {
        AiTask task = task(null, AiTaskManager.PENDING);
        when(quotaConfigService.getEffectiveDailyQuota()).thenReturn(5);
        when(taskMapper.reserveQuota(eq(7L), any(LocalDate.class), eq(5))).thenReturn(1);
        when(taskMapper.insert(task)).thenAnswer(invocation -> {
            task.setId(14L);
            return 1;
        });
        when(taskMapper.markQuotaSettled(14L, "RELEASED")).thenReturn(1);
        doThrow(new RejectedExecutionException("full")).when(executor).execute(any(Runnable.class));

        BizException error = assertThrows(BizException.class,
                () -> taskManager.submit(task, null, id -> { }));

        assertEquals(429, error.getCode());
        assertEquals(AiTaskManager.FAILED, task.getStatus());
        verify(taskMapper).settleQuota(eq(7L), any(LocalDate.class), eq(0));
    }

    @Test
    void staleTaskRecoveryFailsTaskAndReleasesQuota() {
        AiTask stale = task(15L, AiTaskManager.RUNNING);
        stale.setCreatedAt(LocalDateTime.now().minusHours(2));
        when(taskMapper.selectList(any())).thenReturn(List.of(stale));
        when(taskMapper.markQuotaSettled(15L, "RELEASED")).thenReturn(1);

        taskManager.recoverStaleTasks();

        assertEquals(AiTaskManager.FAILED, stale.getStatus());
        assertTrue(stale.getErrorMsg().contains("超时"));
        verify(taskMapper).settleQuota(7L, stale.getQuotaDate(), 0);
    }

    private AiTask task(Long id, String status) {
        AiTask task = new AiTask();
        task.setId(id);
        task.setUserId(7L);
        task.setStatus(status);
        task.setQuotaDate(LocalDate.now());
        task.setQuotaState("RESERVED");
        task.setRetryCount(0);
        return task;
    }
}
