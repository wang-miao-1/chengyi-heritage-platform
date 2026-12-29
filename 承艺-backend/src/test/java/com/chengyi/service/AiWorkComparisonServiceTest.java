package com.chengyi.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.chengyi.common.BizException;
import com.chengyi.dto.AiWorkComparisonVO;
import com.chengyi.entity.AiTask;
import com.chengyi.entity.Work;
import com.chengyi.mapper.AiTaskMapper;
import com.chengyi.mapper.WorkMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiWorkComparisonServiceTest {
    @Mock private WorkMapper workMapper;
    @Mock private AiTaskMapper taskMapper;
    private AiWorkComparisonService service;

    @BeforeEach
    void setUp() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, Work.class);
        TableInfoHelper.initTableInfo(assistant, AiTask.class);
        service = new AiWorkComparisonService(workMapper, taskMapper, new AiReviewResultParser(new ObjectMapper()));
    }

    @Test
    void comparesLatestOwnedReviewsAndReportsDirection() {
        Work base = work(1L, 7L);
        Work target = work(2L, 7L);
        LocalDateTime baseFinished = LocalDateTime.of(2026, 10, 1, 10, 0);
        LocalDateTime targetFinished = LocalDateTime.of(2026, 11, 1, 10, 0);
        AiTask baseTask = task(10L, 1L, 7L, result(20, 20, 24, 16, 80), baseFinished);
        AiTask targetTask = task(20L, 2L, 7L, result(22, 18, 27, 18, 85), targetFinished);
        when(workMapper.selectById(1L)).thenReturn(base);
        when(workMapper.selectById(2L)).thenReturn(target);
        when(taskMapper.selectList(any())).thenReturn(List.of(targetTask, baseTask));

        AiWorkComparisonVO result = service.compare(7L, 1L, 2L);

        assertEquals(5, result.delta().totalScore());
        assertEquals(2, result.delta().composition());
        assertEquals(-2, result.delta().linework());
        assertEquals(List.of("composition", "craft", "completeness"), result.improvedDimensions());
        assertEquals(List.of("linework"), result.regressedDimensions());
        assertEquals(baseFinished, result.base().finishedAt());
        assertEquals(targetFinished, result.target().finishedAt());
    }

    @Test
    void rejectsAnotherUsersWorkBeforeReadingTasks() {
        when(workMapper.selectById(1L)).thenReturn(work(1L, 8L));
        BizException error = assertThrows(BizException.class, () -> service.compare(7L, 1L, 2L));
        assertEquals(403, error.getCode());
        verify(taskMapper, never()).selectList(any());
    }

    @Test
    void malformedStoredJsonBecomesBusinessError() {
        when(workMapper.selectById(1L)).thenReturn(work(1L, 7L));
        when(workMapper.selectById(2L)).thenReturn(work(2L, 7L));
        when(taskMapper.selectList(any())).thenReturn(List.of(
                task(20L, 2L, 7L, "not-json", LocalDateTime.now()),
                task(10L, 1L, 7L, result(20, 20, 24, 16, 80), LocalDateTime.now())));
        BizException error = assertThrows(BizException.class, () -> service.compare(7L, 1L, 2L));
        assertEquals(409, error.getCode());
    }

    private Work work(Long id, Long ownerId) {
        Work work = new Work();
        work.setId(id);
        work.setUserId(ownerId);
        work.setTitle("作品" + id);
        return work;
    }

    private AiTask task(Long id, Long workId, Long userId, String json, LocalDateTime finishedAt) {
        AiTask task = new AiTask();
        task.setId(id);
        task.setWorkId(workId);
        task.setUserId(userId);
        task.setTaskType("REVIEW");
        task.setStatus(AiTaskManager.SUCCESS);
        task.setResultJson(json);
        task.setFinishedAt(finishedAt);
        return task;
    }

    private String result(int composition, int linework, int craft, int completeness, int score) {
        return "{\"score\":" + score + ",\"dimensions\":{\"composition\":" + composition
                + ",\"linework\":" + linework + ",\"craft\":" + craft
                + ",\"completeness\":" + completeness + "}}";
    }
}
