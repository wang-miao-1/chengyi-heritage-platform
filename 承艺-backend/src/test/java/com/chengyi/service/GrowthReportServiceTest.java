package com.chengyi.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.chengyi.dto.GrowthReportVO;
import com.chengyi.entity.AiTask;
import com.chengyi.entity.CourseChapter;
import com.chengyi.entity.LearningNote;
import com.chengyi.entity.LearningProgress;
import com.chengyi.entity.MasterWorkReview;
import com.chengyi.entity.PracticeSubmission;
import com.chengyi.entity.Work;
import com.chengyi.mapper.AiTaskMapper;
import com.chengyi.mapper.CourseChapterMapper;
import com.chengyi.mapper.LearningNoteMapper;
import com.chengyi.mapper.LearningProgressMapper;
import com.chengyi.mapper.MasterWorkReviewMapper;
import com.chengyi.mapper.PracticeSubmissionMapper;
import com.chengyi.mapper.WorkMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GrowthReportServiceTest {
    @Mock private LearningProgressMapper progressMapper;
    @Mock private CourseChapterMapper chapterMapper;
    @Mock private LearningNoteMapper noteMapper;
    @Mock private PracticeSubmissionMapper practiceMapper;
    @Mock private WorkMapper workMapper;
    @Mock private AiTaskMapper taskMapper;
    @Mock private MasterWorkReviewMapper reviewMapper;
    @Mock private AiReviewResultParser resultParser;

    @BeforeEach
    void setUp() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, LearningProgress.class);
        TableInfoHelper.initTableInfo(assistant, LearningNote.class);
        TableInfoHelper.initTableInfo(assistant, PracticeSubmission.class);
        TableInfoHelper.initTableInfo(assistant, Work.class);
        TableInfoHelper.initTableInfo(assistant, AiTask.class);
        TableInfoHelper.initTableInfo(assistant, MasterWorkReview.class);
        TableInfoHelper.initTableInfo(assistant, CourseChapter.class);
    }

    @Test
    void aggregatesOnlyCurrentUsersData() {
        LocalDateTime now = LocalDateTime.now();
        LearningProgress first = progress(7L, 1L, now);
        LearningProgress second = progress(7L, 1L, now);
        second.setChapterId(2L);
        when(progressMapper.selectList(any())).thenReturn(List.of(first, second, progress(8L, 1L, now)));
        when(chapterMapper.selectList(any())).thenReturn(List.of(chapter(1L, 1L), chapter(2L, 1L)));
        when(noteMapper.selectList(any())).thenReturn(List.of(note(7L, now), note(8L, now)));
        when(practiceMapper.selectList(any())).thenReturn(List.of(practice(7L, now), practice(8L, now)));
        Work firstWork = work(11L, 7L, WorkService.STATUS_APPROVED, now);
        Work secondWork = work(12L, 7L, WorkService.STATUS_PENDING, now);
        when(workMapper.selectList(any())).thenReturn(List.of(firstWork, secondWork,
                work(99L, 8L, WorkService.STATUS_APPROVED, now)));
        AiTask firstTask = aiTask(7L, 11L, 80, now);
        AiTask secondTask = aiTask(7L, 12L, 90, now);
        when(taskMapper.selectList(any())).thenReturn(List.of(firstTask, secondTask, aiTask(8L, 99L, 100, now)));
        when(resultParser.parse(any())).thenAnswer(invocation -> {
            String json = invocation.getArgument(0);
            int score = json.contains("80") ? 80 : json.contains("90") ? 90 : 100;
            return java.util.Optional.of(new AiReviewResultParser.ParsedReview(20, 20, 25, 15, score));
        });
        when(reviewMapper.selectList(any())).thenReturn(List.of(review(11L, 70, now), review(12L, 90, now),
                review(99L, 100, now)));

        GrowthReportService service = service();
        GrowthReportVO report = service.report(7L);

        assertEquals(1, report.learning().courseCount());
        assertEquals(1, report.learning().completedCourseCount());
        assertEquals(2, report.learning().startedChapterCount());
        assertEquals(100.0, report.learning().chapterCompletionRate());
        assertEquals(1, report.learning().noteCount());
        assertEquals(1, report.learning().practiceCount());
        assertEquals(2, report.works().totalCount());
        assertEquals(1, report.works().exhibitedCount());
        assertEquals(50.0, report.works().exhibitionRate());
        assertEquals(85.0, report.ai().averageScore());
        assertEquals(90, report.ai().bestScore());
        assertEquals(80.0, report.masterReviews().averageScore());
        assertEquals(6, report.recentActivity().size());
        GrowthReportVO.MonthlyActivity current = report.recentActivity().get(5);
        assertEquals(YearMonth.now().toString(), current.month());
        assertEquals(10, current.totalCount());
        assertFalse(report.suggestions().isEmpty());
    }

    private GrowthReportService service() {
        return new GrowthReportService(progressMapper, chapterMapper, noteMapper, practiceMapper,
                workMapper, taskMapper, reviewMapper, resultParser);
    }

    private LearningProgress progress(Long userId, Long courseId, LocalDateTime now) {
        LearningProgress item = new LearningProgress();
        item.setUserId(userId);
        item.setCourseId(courseId);
        item.setChapterId(1L);
        item.setCompletedAt(now);
        item.setUpdatedAt(now);
        return item;
    }

    private CourseChapter chapter(Long id, Long courseId) {
        CourseChapter item = new CourseChapter();
        item.setId(id);
        item.setCourseId(courseId);
        return item;
    }

    private LearningNote note(Long userId, LocalDateTime now) {
        LearningNote item = new LearningNote();
        item.setUserId(userId);
        item.setCreatedAt(now);
        return item;
    }

    private PracticeSubmission practice(Long userId, LocalDateTime now) {
        PracticeSubmission item = new PracticeSubmission();
        item.setUserId(userId);
        item.setCreatedAt(now);
        return item;
    }

    private Work work(Long id, Long userId, String status, LocalDateTime now) {
        Work item = new Work();
        item.setId(id);
        item.setUserId(userId);
        item.setStatus(status);
        item.setCreatedAt(now);
        return item;
    }

    private AiTask aiTask(Long userId, Long workId, int score, LocalDateTime now) {
        AiTask item = new AiTask();
        item.setUserId(userId);
        item.setWorkId(workId);
        item.setTaskType("REVIEW");
        item.setStatus(AiTaskManager.SUCCESS);
        item.setResultJson("{\"score\":" + score + "}");
        item.setFinishedAt(now);
        return item;
    }

    private MasterWorkReview review(Long workId, int score, LocalDateTime now) {
        MasterWorkReview item = new MasterWorkReview();
        item.setWorkId(workId);
        item.setTotalScore(score);
        item.setUpdatedAt(now);
        return item;
    }
}
