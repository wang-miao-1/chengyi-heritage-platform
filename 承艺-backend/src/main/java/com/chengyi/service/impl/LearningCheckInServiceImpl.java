package com.chengyi.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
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
import com.chengyi.service.LearningCheckInService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class LearningCheckInServiceImpl implements LearningCheckInService {
    private final LearningCheckInMapper checkInMapper;
    private final CourseMapper courseMapper;
    private final CourseChapterMapper chapterMapper;
    private final UserMapper userMapper;

    public LearningCheckInServiceImpl(LearningCheckInMapper checkInMapper, CourseMapper courseMapper,
                                      CourseChapterMapper chapterMapper, UserMapper userMapper) {
        this.checkInMapper = checkInMapper;
        this.courseMapper = courseMapper;
        this.chapterMapper = chapterMapper;
        this.userMapper = userMapper;
    }

    @Override
    @Transactional
    public LearningCheckInVO checkIn(Long userId, CheckInRequest request) {
        User user = userMapper.lockById(userId);
        if (user == null) {
            throw new BizException(401, "登录状态无效，请重新登录");
        }
        requirePublishedChapter(request.courseId(), request.chapterId());
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        LearningCheckIn checkIn = checkInMapper.selectOne(Wrappers.<LearningCheckIn>lambdaQuery()
                .eq(LearningCheckIn::getUserId, userId)
                .eq(LearningCheckIn::getCourseId, request.courseId())
                .eq(LearningCheckIn::getCheckInDate, today)
                .last("LIMIT 1"));
        if (checkIn == null) {
            checkIn = new LearningCheckIn();
            checkIn.setUserId(userId);
            checkIn.setCourseId(request.courseId());
            checkIn.setCheckInDate(today);
            checkIn.setCreatedAt(now);
            applyRequest(checkIn, request, now);
            checkInMapper.insert(checkIn);
        } else {
            applyRequest(checkIn, request, now);
            checkInMapper.updateById(checkIn);
        }
        return toVO(checkIn);
    }

    @Override
    public List<LearningCheckInVO> history(Long userId, Long courseId, Long chapterId) {
        return checkInMapper.selectList(Wrappers.<LearningCheckIn>lambdaQuery()
                        .eq(LearningCheckIn::getUserId, userId)
                        .eq(courseId != null, LearningCheckIn::getCourseId, courseId)
                        .eq(chapterId != null, LearningCheckIn::getChapterId, chapterId)
                        .orderByDesc(LearningCheckIn::getCheckInDate)
                        .orderByDesc(LearningCheckIn::getId)).stream()
                .map(this::toVO).toList();
    }

    @Override
    public LearningCheckInStatsVO stats(Long userId, Long courseId) {
        List<LearningCheckIn> records = checkInMapper.selectList(Wrappers.<LearningCheckIn>lambdaQuery()
                .eq(LearningCheckIn::getUserId, userId)
                .eq(courseId != null, LearningCheckIn::getCourseId, courseId));
        Set<LocalDate> dates = records.stream().map(LearningCheckIn::getCheckInDate).collect(Collectors.toSet());
        long totalMinutes = records.stream().mapToLong(LearningCheckIn::getDurationMinutes).sum();
        return new LearningCheckInStatsVO(records.size(), currentStreak(dates), totalMinutes);
    }

    private int currentStreak(Set<LocalDate> dates) {
        LocalDate cursor = LocalDate.now();
        if (!dates.contains(cursor)) {
            cursor = cursor.minusDays(1);
        }
        int streak = 0;
        while (dates.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    private void requirePublishedChapter(Long courseId, Long chapterId) {
        Course course = courseMapper.selectById(courseId);
        CourseChapter chapter = chapterMapper.selectById(chapterId);
        if (course == null || !"PUBLISHED".equals(course.getStatus())
                || chapter == null || !courseId.equals(chapter.getCourseId())) {
            throw new BizException(404, "课程章节不存在");
        }
    }

    private void applyRequest(LearningCheckIn checkIn, CheckInRequest request, LocalDateTime now) {
        checkIn.setChapterId(request.chapterId());
        checkIn.setDurationMinutes(request.durationMinutes());
        checkIn.setReflection(request.reflection() == null || request.reflection().isBlank()
                ? null : request.reflection().trim());
        checkIn.setUpdatedAt(now);
    }

    private LearningCheckInVO toVO(LearningCheckIn checkIn) {
        return new LearningCheckInVO(checkIn.getId(), checkIn.getCourseId(), checkIn.getChapterId(),
                checkIn.getCheckInDate(), checkIn.getDurationMinutes(), checkIn.getReflection(),
                checkIn.getCreatedAt(), checkIn.getUpdatedAt());
    }
}
