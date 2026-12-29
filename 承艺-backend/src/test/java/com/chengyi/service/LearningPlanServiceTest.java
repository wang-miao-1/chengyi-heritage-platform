package com.chengyi.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.chengyi.common.BizException;
import com.chengyi.dto.LearningPlanRequest;
import com.chengyi.dto.LearningPlanVO;
import com.chengyi.entity.Course;
import com.chengyi.entity.CourseChapter;
import com.chengyi.entity.LearningCheckIn;
import com.chengyi.entity.LearningPlan;
import com.chengyi.entity.LearningProgress;
import com.chengyi.mapper.CourseChapterMapper;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.LearningCheckInMapper;
import com.chengyi.mapper.LearningPlanMapper;
import com.chengyi.mapper.LearningProgressMapper;
import com.chengyi.service.impl.LearningPlanServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LearningPlanServiceTest {
    private static final Long USER_ID = 9L;
    private static final Long COURSE_ID = 3L;

    @Mock private LearningPlanMapper planMapper;
    @Mock private CourseMapper courseMapper;
    @Mock private CourseChapterMapper chapterMapper;
    @Mock private LearningProgressMapper progressMapper;
    @Mock private LearningCheckInMapper checkInMapper;
    @InjectMocks private LearningPlanServiceImpl planService;

    @BeforeEach
    void setUp() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, LearningPlan.class);
        TableInfoHelper.initTableInfo(assistant, CourseChapter.class);
        TableInfoHelper.initTableInfo(assistant, LearningProgress.class);
        TableInfoHelper.initTableInfo(assistant, LearningCheckIn.class);
    }

    @Test
    void weekStartMustBeMonday() {
        LearningPlanRequest request = request(currentWeek().plusDays(1), 1, 60);

        BizException error = assertThrows(BizException.class, () -> planService.create(USER_ID, request));

        assertEquals(400, error.getCode());
        assertTrue(error.getMessage().contains("周一"));
        verifyNoInteractions(planMapper);
    }

    @Test
    void pastWeekCannotBeCreated() {
        LearningPlanRequest request = request(currentWeek().minusWeeks(1), 1, 60);

        BizException error = assertThrows(BizException.class, () -> planService.create(USER_ID, request));

        assertEquals(400, error.getCode());
        assertTrue(error.getMessage().contains("过去周"));
        verifyNoInteractions(planMapper);
    }

    @Test
    void targetChaptersCannotExceedActualCourseChapters() {
        prepareCourse(2);

        BizException error = assertThrows(BizException.class,
                () -> planService.create(USER_ID, request(currentWeek(), 3, 60)));

        assertEquals(400, error.getCode());
        assertTrue(error.getMessage().contains("实际章节数"));
        verify(planMapper, never()).insert(any(LearningPlan.class));
    }

    @Test
    void duplicateCourseWeekIsRejectedEvenWhenExistingPlanWasCancelled() {
        prepareCourse(3);
        LearningPlan existing = plan(USER_ID, currentWeek(), 1, 60);
        existing.setId(88L);
        existing.setStatus(LearningPlanServiceImpl.STATUS_CANCELLED);
        existing.setCancelledAt(LocalDateTime.now());
        when(planMapper.selectOne(any())).thenReturn(existing);

        BizException error = assertThrows(BizException.class,
                () -> planService.create(USER_ID, request(currentWeek(), 2, 60)));

        assertEquals(409, error.getCode());
        assertTrue(error.getMessage().contains("已存在"));
        verify(planMapper, never()).insert(any(LearningPlan.class));
    }

    @Test
    void otherUsersPlansCannotBeReadUpdatedOrCancelled() {
        LearningPlan other = plan(8L, currentWeek(), 1, 60);
        other.setId(88L);
        when(planMapper.selectById(88L)).thenReturn(other);

        BizException read = assertThrows(BizException.class, () -> planService.get(USER_ID, 88L));
        BizException update = assertThrows(BizException.class,
                () -> planService.update(USER_ID, 88L, request(currentWeek(), 1, 60)));
        BizException cancel = assertThrows(BizException.class, () -> planService.cancel(USER_ID, 88L));

        assertEquals(403, read.getCode());
        assertEquals(403, update.getCode());
        assertEquals(403, cancel.getCode());
        verify(planMapper, never()).updateById(any(LearningPlan.class));
        verifyNoInteractions(progressMapper, checkInMapper);
    }

    @Test
    void statisticsUseHalfOpenWeekDeduplicateChaptersAndExcludeOtherUsersCoursesAndOrphans() {
        LocalDate week = currentWeek();
        LocalDateTime start = week.atStartOfDay();
        LocalDateTime end = week.plusWeeks(1).atStartOfDay();
        LearningPlan plan = existingPlan(88L, USER_ID, week, 2, 120);
        prepareCourse(3);
        when(progressMapper.selectList(any())).thenReturn(List.of(
                progress(USER_ID, COURSE_ID, 10L, start),
                progress(USER_ID, COURSE_ID, 10L, start.plusHours(2)),
                progress(USER_ID, COURSE_ID, 11L, end),
                progress(USER_ID, COURSE_ID, 11L, start.minusNanos(1)),
                progress(8L, COURSE_ID, 11L, start.plusDays(1)),
                progress(USER_ID, 4L, 11L, start.plusDays(1)),
                progress(USER_ID, COURSE_ID, 99L, start.plusDays(1)),
                progress(USER_ID, COURSE_ID, 12L, null)));
        when(checkInMapper.selectList(any())).thenReturn(List.of(
                checkIn(USER_ID, COURSE_ID, week, 30),
                checkIn(USER_ID, COURSE_ID, week.plusDays(6), 60),
                checkIn(USER_ID, COURSE_ID, week.plusWeeks(1), 100),
                checkIn(USER_ID, COURSE_ID, week.minusDays(1), 100),
                checkIn(8L, COURSE_ID, week.plusDays(2), 100),
                checkIn(USER_ID, 4L, week.plusDays(2), 100)));

        LearningPlanVO result = planService.get(USER_ID, 88L);

        assertEquals(1, result.completedChapters());
        assertEquals(90L, result.learningMinutes());
        assertEquals(50.0, result.chapterProgress());
        assertEquals(75.0, result.minuteProgress());
        assertFalse(result.completed());
        assertEquals("剪纸入门", result.courseTitle());
        assertEquals("/covers/jianzhi.jpg", result.courseCoverUrl());
        assertEquals(week.plusDays(6), result.weekEnd());
    }

    @Test
    void chapterAndMinuteTargetsMustBothBeCompleted() {
        LearningPlan plan = existingPlan(88L, USER_ID, currentWeek(), 2, 90);
        prepareCourse(3);
        when(progressMapper.selectList(any())).thenReturn(List.of(
                progress(USER_ID, COURSE_ID, 10L, currentWeek().atTime(8, 0)),
                progress(USER_ID, COURSE_ID, 11L, currentWeek().atTime(9, 0))));
        when(checkInMapper.selectList(any())).thenReturn(List.of(
                checkIn(USER_ID, COURSE_ID, currentWeek(), 30),
                checkIn(USER_ID, COURSE_ID, currentWeek().plusDays(1), 60)));

        LearningPlanVO result = planService.get(USER_ID, 88L);

        assertTrue(result.completed());
        assertEquals(100.0, result.chapterProgress());
        assertEquals(100.0, result.minuteProgress());
        assertFalse(result.overdue());
        assertTrue(result.reminderMessage().contains("已完成"));
    }

    @Test
    void meetingOnlyChapterTargetDoesNotCompletePlan() {
        LearningPlan plan = existingPlan(88L, USER_ID, currentWeek(), 1, 60);
        prepareCourse(3);
        when(progressMapper.selectList(any())).thenReturn(List.of(
                progress(USER_ID, COURSE_ID, 10L, currentWeek().atTime(8, 0))));
        when(checkInMapper.selectList(any())).thenReturn(List.of(
                checkIn(USER_ID, COURSE_ID, currentWeek(), 59)));

        LearningPlanVO result = planService.get(USER_ID, 88L);

        assertFalse(result.completed());
        assertTrue(result.reminderMessage().contains("1 分钟"));
    }

    @Test
    void endedIncompleteWeekIsOverdueWithExplicitReminder() {
        LearningPlan plan = existingPlan(88L, USER_ID, currentWeek().minusWeeks(1), 2, 90);
        prepareCourse(3);

        LearningPlanVO result = planService.get(USER_ID, 88L);

        assertTrue(result.overdue());
        assertFalse(result.completed());
        assertTrue(result.reminderMessage().contains("本周已结束"));
        assertTrue(result.reminderMessage().contains("目标未完成"));
    }

    @Test
    void cancellationIsIdempotentKeepsHistoryStopsReminderAndPreventsUpdate() {
        LearningPlan plan = existingPlan(88L, USER_ID, currentWeek().minusWeeks(1), 2, 90);
        prepareCourse(3);

        LearningPlanVO first = planService.cancel(USER_ID, 88L);
        LearningPlanVO repeated = planService.cancel(USER_ID, 88L);

        assertEquals(LearningPlanServiceImpl.STATUS_CANCELLED, first.status());
        assertEquals(first.cancelledAt(), repeated.cancelledAt());
        assertFalse(repeated.overdue());
        assertFalse(repeated.completed());
        assertNull(repeated.reminderMessage());
        verify(planMapper, times(1)).updateById(plan);

        BizException update = assertThrows(BizException.class,
                () -> planService.update(USER_ID, 88L, request(currentWeek(), 1, 60)));
        assertEquals(409, update.getCode());
        assertTrue(update.getMessage().contains("不能修改"));
        verify(planMapper, times(1)).updateById(plan);
    }

    @Test
    void scopesUseCurrentMondayAsExclusiveHistoryBoundary() {
        LearningPlan previous = plan(USER_ID, currentWeek().minusWeeks(1), 1, 30);
        previous.setId(1L);
        LearningPlan current = plan(USER_ID, currentWeek(), 1, 30);
        current.setId(2L);
        LearningPlan future = plan(USER_ID, currentWeek().plusWeeks(1), 1, 30);
        future.setId(3L);
        LearningPlan otherUser = plan(8L, currentWeek(), 1, 30);
        otherUser.setId(4L);
        when(planMapper.selectList(any())).thenReturn(List.of(previous, current, future, otherUser));
        prepareCourse(3);

        Set<Long> currentIds = ids(planService.list(USER_ID, "current"));
        Set<Long> historyIds = ids(planService.list(USER_ID, "history"));
        Set<Long> allIds = ids(planService.list(USER_ID, "all"));

        assertEquals(Set.of(2L), currentIds);
        assertEquals(Set.of(1L), historyIds);
        assertEquals(Set.of(1L, 2L, 3L), allIds);
    }

    private Set<Long> ids(List<LearningPlanVO> plans) {
        return plans.stream().map(LearningPlanVO::id).collect(Collectors.toSet());
    }

    private void prepareCourse(int chapterCount) {
        Course course = new Course();
        course.setId(COURSE_ID);
        course.setTitle("剪纸入门");
        course.setCoverUrl("/covers/jianzhi.jpg");
        course.setStatus("PUBLISHED");
        when(courseMapper.selectById(COURSE_ID)).thenReturn(course);
        List<CourseChapter> chapters = new ArrayList<>();
        for (int index = 0; index < chapterCount; index++) {
            CourseChapter chapter = new CourseChapter();
            chapter.setId(10L + index);
            chapter.setCourseId(COURSE_ID);
            chapters.add(chapter);
        }
        when(chapterMapper.selectList(any())).thenReturn(chapters);
    }

    private LearningPlanRequest request(LocalDate weekStart, int chapters, int minutes) {
        return new LearningPlanRequest(COURSE_ID, weekStart, chapters, minutes);
    }

    private LearningPlan existingPlan(Long id, Long userId, LocalDate weekStart, int chapters, int minutes) {
        LearningPlan plan = plan(userId, weekStart, chapters, minutes);
        plan.setId(id);
        when(planMapper.selectById(id)).thenReturn(plan);
        return plan;
    }

    private LearningPlan plan(Long userId, LocalDate weekStart, int chapters, int minutes) {
        LearningPlan plan = new LearningPlan();
        plan.setUserId(userId);
        plan.setCourseId(COURSE_ID);
        plan.setWeekStart(weekStart);
        plan.setTargetChapters(chapters);
        plan.setTargetMinutes(minutes);
        plan.setStatus(LearningPlanServiceImpl.STATUS_ACTIVE);
        plan.setCreatedAt(LocalDateTime.now());
        plan.setUpdatedAt(plan.getCreatedAt());
        return plan;
    }

    private LearningProgress progress(Long userId, Long courseId, Long chapterId, LocalDateTime completedAt) {
        LearningProgress progress = new LearningProgress();
        progress.setUserId(userId);
        progress.setCourseId(courseId);
        progress.setChapterId(chapterId);
        progress.setCompletedAt(completedAt);
        return progress;
    }

    private LearningCheckIn checkIn(Long userId, Long courseId, LocalDate date, int minutes) {
        LearningCheckIn checkIn = new LearningCheckIn();
        checkIn.setUserId(userId);
        checkIn.setCourseId(courseId);
        checkIn.setCheckInDate(date);
        checkIn.setDurationMinutes(minutes);
        return checkIn;
    }

    private LocalDate currentWeek() {
        return LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
