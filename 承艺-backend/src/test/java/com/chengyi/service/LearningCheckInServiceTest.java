package com.chengyi.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.chengyi.common.BizException;
import com.chengyi.dto.CheckInRequest;
import com.chengyi.dto.LearningCheckInStatsVO;
import com.chengyi.dto.LearningCheckInVO;
import com.chengyi.entity.Course;
import com.chengyi.entity.CourseChapter;
import com.chengyi.entity.LearningCheckIn;
import com.chengyi.entity.User;
import com.chengyi.mapper.CourseChapterMapper;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.LearningCheckInMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.service.impl.LearningCheckInServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LearningCheckInServiceTest {
    @Mock private LearningCheckInMapper checkInMapper;
    @Mock private CourseMapper courseMapper;
    @Mock private CourseChapterMapper chapterMapper;
    @Mock private UserMapper userMapper;
    @InjectMocks private LearningCheckInServiceImpl checkInService;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), LearningCheckIn.class);
    }

    @Test
    void sameCourseOnSameDayUpdatesInsteadOfInserting() {
        prepareValidChapter();
        LearningCheckIn existing = record(3L, LocalDate.now(), 20);
        existing.setId(88L);
        existing.setChapterId(4L);
        when(checkInMapper.selectOne(any())).thenReturn(existing);

        LearningCheckInVO result = checkInService.checkIn(9L, new CheckInRequest(3L, 4L, 45, "  新的心得  "));

        assertEquals(88L, result.id());
        assertEquals(45, result.durationMinutes());
        assertEquals("新的心得", result.reflection());
        verify(checkInMapper).updateById(existing);
        verify(checkInMapper, never()).insert(any(LearningCheckIn.class));
    }

    @Test
    void firstCheckInUsesServerDateAndClearsBlankReflection() {
        prepareValidChapter();
        when(checkInMapper.selectOne(any())).thenReturn(null);

        LearningCheckInVO result = checkInService.checkIn(9L, new CheckInRequest(3L, 4L, 30, "  "));

        assertEquals(LocalDate.now(), result.checkInDate());
        assertEquals(30, result.durationMinutes());
        assertNull(result.reflection());
        verify(checkInMapper).insert(any(LearningCheckIn.class));
        verify(checkInMapper, never()).updateById(any(LearningCheckIn.class));
    }

    @Test
    void checkInRejectsChapterOutsidePublishedCourse() {
        User user = new User();
        when(userMapper.lockById(9L)).thenReturn(user);
        Course course = publishedCourse();
        course.setStatus("DRAFT");
        when(courseMapper.selectById(3L)).thenReturn(course);
        when(chapterMapper.selectById(4L)).thenReturn(chapter(4L));

        BizException error = assertThrows(BizException.class,
                () -> checkInService.checkIn(9L, new CheckInRequest(3L, 4L, 30, null)));

        assertEquals(404, error.getCode());
        verify(checkInMapper, never()).insert(any(LearningCheckIn.class));
        verify(checkInMapper, never()).updateById(any(LearningCheckIn.class));
    }

    @Test
    void statsCountsDistinctConsecutiveDatesAndTotalMinutes() {
        LocalDate today = LocalDate.now();
        when(checkInMapper.selectList(any())).thenReturn(List.of(
                record(3L, today, 30), record(4L, today, 20),
                record(3L, today.minusDays(1), 40), record(3L, today.minusDays(3), 90)));

        LearningCheckInStatsVO stats = checkInService.stats(9L, null);

        assertEquals(4, stats.checkInCount());
        assertEquals(2, stats.currentStreakDays());
        assertEquals(180, stats.totalDurationMinutes());
    }

    private void prepareValidChapter() {
        when(userMapper.lockById(9L)).thenReturn(new User());
        when(courseMapper.selectById(3L)).thenReturn(publishedCourse());
        when(chapterMapper.selectById(4L)).thenReturn(chapter(4L));
    }

    private Course publishedCourse() {
        Course course = new Course();
        course.setId(3L);
        course.setStatus("PUBLISHED");
        return course;
    }

    private CourseChapter chapter(Long id) {
        CourseChapter chapter = new CourseChapter();
        chapter.setId(id);
        chapter.setCourseId(3L);
        return chapter;
    }

    private LearningCheckIn record(Long courseId, LocalDate date, int minutes) {
        LearningCheckIn record = new LearningCheckIn();
        record.setUserId(9L);
        record.setCourseId(courseId);
        record.setChapterId(4L);
        record.setCheckInDate(date);
        record.setDurationMinutes(minutes);
        return record;
    }
}
