package com.chengyi.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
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
import com.chengyi.service.LearningPlanService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class LearningPlanServiceImpl implements LearningPlanService {
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_CANCELLED = "CANCELLED";
    private static final int MAX_WEEKLY_MINUTES = 10080;
    private static final String SCOPE_CURRENT = "current";
    private static final String SCOPE_HISTORY = "history";
    private static final String SCOPE_ALL = "all";

    private final LearningPlanMapper planMapper;
    private final CourseMapper courseMapper;
    private final CourseChapterMapper chapterMapper;
    private final LearningProgressMapper progressMapper;
    private final LearningCheckInMapper checkInMapper;

    public LearningPlanServiceImpl(LearningPlanMapper planMapper, CourseMapper courseMapper,
                                   CourseChapterMapper chapterMapper, LearningProgressMapper progressMapper,
                                   LearningCheckInMapper checkInMapper) {
        this.planMapper = planMapper;
        this.courseMapper = courseMapper;
        this.chapterMapper = chapterMapper;
        this.progressMapper = progressMapper;
        this.checkInMapper = checkInMapper;
    }

    @Override
    public List<LearningPlanVO> list(Long userId, String scope) {
        String normalizedScope = normalizeScope(scope);
        LocalDate currentWeek = currentWeekStart();
        return planMapper.selectList(Wrappers.<LearningPlan>lambdaQuery()
                        .eq(LearningPlan::getUserId, userId)
                        .eq(SCOPE_CURRENT.equals(normalizedScope), LearningPlan::getWeekStart, currentWeek)
                        .lt(SCOPE_HISTORY.equals(normalizedScope), LearningPlan::getWeekStart, currentWeek)
                        .orderByDesc(LearningPlan::getWeekStart)
                        .orderByDesc(LearningPlan::getId)).stream()
                .filter(plan -> userId.equals(plan.getUserId()))
                .filter(plan -> inScope(plan, normalizedScope, currentWeek))
                .map(this::toVO)
                .toList();
    }

    @Override
    @Transactional
    public LearningPlanVO create(Long userId, LearningPlanRequest request) {
        validateRequest(request);
        requireNoDuplicate(userId, request.courseId(), request.weekStart(), null);
        LocalDateTime now = LocalDateTime.now();
        LearningPlan plan = new LearningPlan();
        plan.setUserId(userId);
        plan.setCourseId(request.courseId());
        plan.setWeekStart(request.weekStart());
        plan.setTargetChapters(request.targetChapters());
        plan.setTargetMinutes(request.targetMinutes());
        plan.setStatus(STATUS_ACTIVE);
        plan.setCreatedAt(now);
        plan.setUpdatedAt(now);
        try {
            planMapper.insert(plan);
        } catch (DuplicateKeyException ex) {
            throw duplicatePlan();
        }
        return toVO(plan);
    }

    @Override
    public LearningPlanVO get(Long userId, Long planId) {
        return toVO(requireOwnPlan(userId, planId));
    }

    @Override
    @Transactional
    public LearningPlanVO update(Long userId, Long planId, LearningPlanRequest request) {
        LearningPlan plan = requireOwnPlan(userId, planId);
        if (STATUS_CANCELLED.equals(plan.getStatus())) {
            throw new BizException(409, "已取消的学习计划不能修改");
        }
        validateRequest(request);
        requireNoDuplicate(userId, request.courseId(), request.weekStart(), planId);
        plan.setCourseId(request.courseId());
        plan.setWeekStart(request.weekStart());
        plan.setTargetChapters(request.targetChapters());
        plan.setTargetMinutes(request.targetMinutes());
        plan.setUpdatedAt(LocalDateTime.now());
        try {
            planMapper.updateById(plan);
        } catch (DuplicateKeyException ex) {
            throw duplicatePlan();
        }
        return toVO(plan);
    }

    @Override
    @Transactional
    public LearningPlanVO cancel(Long userId, Long planId) {
        LearningPlan plan = requireOwnPlan(userId, planId);
        if (STATUS_CANCELLED.equals(plan.getStatus())) {
            return toVO(plan);
        }
        LocalDateTime now = LocalDateTime.now();
        plan.setStatus(STATUS_CANCELLED);
        plan.setCancelledAt(now);
        plan.setUpdatedAt(now);
        planMapper.updateById(plan);
        return toVO(plan);
    }

    private void validateRequest(LearningPlanRequest request) {
        if (request.weekStart() == null || request.weekStart().getDayOfWeek() != DayOfWeek.MONDAY) {
            throw new BizException(400, "周开始日期必须是周一");
        }
        if (request.weekStart().isBefore(currentWeekStart())) {
            throw new BizException(400, "不能创建或修改过去周的学习计划");
        }
        if (request.targetMinutes() == null || request.targetMinutes() < 1
                || request.targetMinutes() > MAX_WEEKLY_MINUTES) {
            throw new BizException(400, "每周目标学习时长须在 1 至 10080 分钟之间");
        }
        if (request.targetChapters() == null || request.targetChapters() < 1) {
            throw new BizException(400, "目标章节数必须大于 0");
        }
        Course course = courseMapper.selectById(request.courseId());
        if (course == null || !"PUBLISHED".equals(course.getStatus())) {
            throw new BizException(404, "课程不存在");
        }
        int chapterCount = chapterMapper.selectList(Wrappers.<CourseChapter>lambdaQuery()
                .eq(CourseChapter::getCourseId, request.courseId())).size();
        if (request.targetChapters() > chapterCount) {
            throw new BizException(400, "目标章节数不能超过课程实际章节数（" + chapterCount + "）");
        }
    }

    private LearningPlan requireOwnPlan(Long userId, Long planId) {
        LearningPlan plan = planMapper.selectById(planId);
        if (plan == null) {
            throw new BizException(404, "学习计划不存在");
        }
        if (!userId.equals(plan.getUserId())) {
            throw new BizException(403, "无权操作他人的学习计划");
        }
        return plan;
    }

    private void requireNoDuplicate(Long userId, Long courseId, LocalDate weekStart, Long excludedId) {
        LearningPlan existing = planMapper.selectOne(Wrappers.<LearningPlan>lambdaQuery()
                .eq(LearningPlan::getUserId, userId)
                .eq(LearningPlan::getCourseId, courseId)
                .eq(LearningPlan::getWeekStart, weekStart)
                .last("LIMIT 1"));
        if (existing != null && !Objects.equals(existing.getId(), excludedId)) {
            throw duplicatePlan();
        }
    }

    private BizException duplicatePlan() {
        return new BizException(409, "该课程本周已存在学习计划（含已取消计划）");
    }

    private LearningPlanVO toVO(LearningPlan plan) {
        LocalDate weekStart = plan.getWeekStart();
        LocalDate nextWeekStart = weekStart.plusWeeks(1);
        LocalDateTime startAt = weekStart.atStartOfDay();
        LocalDateTime endAt = nextWeekStart.atStartOfDay();
        Course course = courseMapper.selectById(plan.getCourseId());
        Set<Long> courseChapterIds = chapterMapper.selectList(Wrappers.<CourseChapter>lambdaQuery()
                        .eq(CourseChapter::getCourseId, plan.getCourseId())).stream()
                .map(CourseChapter::getId)
                .collect(Collectors.toSet());

        List<LearningProgress> progressRecords = progressMapper.selectList(Wrappers.<LearningProgress>lambdaQuery()
                .eq(LearningProgress::getUserId, plan.getUserId())
                .eq(LearningProgress::getCourseId, plan.getCourseId())
                .isNotNull(LearningProgress::getCompletedAt)
                .ge(LearningProgress::getCompletedAt, startAt)
                .lt(LearningProgress::getCompletedAt, endAt));
        int completedChapters = (int) progressRecords.stream()
                .filter(item -> Objects.equals(plan.getUserId(), item.getUserId())
                        && Objects.equals(plan.getCourseId(), item.getCourseId()))
                .filter(item -> item.getCompletedAt() != null
                        && !item.getCompletedAt().isBefore(startAt) && item.getCompletedAt().isBefore(endAt))
                .map(LearningProgress::getChapterId)
                .filter(courseChapterIds::contains)
                .distinct()
                .count();

        List<LearningCheckIn> checkIns = checkInMapper.selectList(Wrappers.<LearningCheckIn>lambdaQuery()
                .eq(LearningCheckIn::getUserId, plan.getUserId())
                .eq(LearningCheckIn::getCourseId, plan.getCourseId())
                .ge(LearningCheckIn::getCheckInDate, weekStart)
                .lt(LearningCheckIn::getCheckInDate, nextWeekStart));
        long learningMinutes = checkIns.stream()
                .filter(item -> Objects.equals(plan.getUserId(), item.getUserId())
                        && Objects.equals(plan.getCourseId(), item.getCourseId()))
                .filter(item -> item.getCheckInDate() != null
                        && !item.getCheckInDate().isBefore(weekStart) && item.getCheckInDate().isBefore(nextWeekStart))
                .filter(item -> item.getDurationMinutes() != null && item.getDurationMinutes() > 0)
                .mapToLong(LearningCheckIn::getDurationMinutes)
                .sum();

        boolean active = STATUS_ACTIVE.equals(plan.getStatus());
        boolean completed = active && completedChapters >= plan.getTargetChapters()
                && learningMinutes >= plan.getTargetMinutes();
        boolean overdue = active && weekStart.isBefore(currentWeekStart()) && !completed;
        String reminderMessage = reminderMessage(plan, completed, overdue, completedChapters, learningMinutes);
        return new LearningPlanVO(plan.getId(), plan.getCourseId(),
                course == null ? null : course.getTitle(), course == null ? null : course.getCoverUrl(),
                weekStart, weekStart.plusDays(6), plan.getTargetChapters(), plan.getTargetMinutes(), plan.getStatus(),
                completedChapters, learningMinutes,
                progress(completedChapters, plan.getTargetChapters()), progress(learningMinutes, plan.getTargetMinutes()),
                completed, overdue, reminderMessage, plan.getCancelledAt(), plan.getCreatedAt(), plan.getUpdatedAt());
    }

    private String reminderMessage(LearningPlan plan, boolean completed, boolean overdue,
                                   int completedChapters, long learningMinutes) {
        if (STATUS_CANCELLED.equals(plan.getStatus())) {
            return null;
        }
        if (completed) {
            return "本周学习目标已完成";
        }
        long remainingChapters = Math.max(0L, plan.getTargetChapters() - (long) completedChapters);
        long remainingMinutes = Math.max(0L, plan.getTargetMinutes() - learningMinutes);
        String remaining = "还需完成 " + remainingChapters + " 个章节、" + remainingMinutes + " 分钟学习";
        return overdue ? "本周已结束，目标未完成：" + remaining : remaining;
    }

    private double progress(long actual, int target) {
        return Math.round(Math.min(100.0, actual * 100.0 / target) * 10.0) / 10.0;
    }

    private String normalizeScope(String scope) {
        String normalized = scope == null || scope.isBlank() ? SCOPE_ALL : scope.trim().toLowerCase(Locale.ROOT);
        if (!Set.of(SCOPE_CURRENT, SCOPE_HISTORY, SCOPE_ALL).contains(normalized)) {
            throw new BizException(400, "scope 仅支持 current、history 或 all");
        }
        return normalized;
    }

    private boolean inScope(LearningPlan plan, String scope, LocalDate currentWeek) {
        return switch (scope) {
            case SCOPE_CURRENT -> currentWeek.equals(plan.getWeekStart());
            case SCOPE_HISTORY -> plan.getWeekStart().isBefore(currentWeek);
            default -> true;
        };
    }

    private LocalDate currentWeekStart() {
        return LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
