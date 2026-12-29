package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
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
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class GrowthReportService {
    private final LearningProgressMapper progressMapper;
    private final CourseChapterMapper chapterMapper;
    private final LearningNoteMapper noteMapper;
    private final PracticeSubmissionMapper practiceMapper;
    private final WorkMapper workMapper;
    private final AiTaskMapper taskMapper;
    private final MasterWorkReviewMapper reviewMapper;
    private final AiReviewResultParser resultParser;

    public GrowthReportService(LearningProgressMapper progressMapper, CourseChapterMapper chapterMapper,
                               LearningNoteMapper noteMapper, PracticeSubmissionMapper practiceMapper,
                               WorkMapper workMapper, AiTaskMapper taskMapper,
                               MasterWorkReviewMapper reviewMapper, AiReviewResultParser resultParser) {
        this.progressMapper = progressMapper;
        this.chapterMapper = chapterMapper;
        this.noteMapper = noteMapper;
        this.practiceMapper = practiceMapper;
        this.workMapper = workMapper;
        this.taskMapper = taskMapper;
        this.reviewMapper = reviewMapper;
        this.resultParser = resultParser;
    }

    public GrowthReportVO report(Long userId) {
        List<LearningProgress> progress = progressMapper.selectList(Wrappers.<LearningProgress>lambdaQuery()
                        .eq(LearningProgress::getUserId, userId)).stream()
                .filter(item -> userId.equals(item.getUserId())).toList();
        List<LearningNote> notes = noteMapper.selectList(Wrappers.<LearningNote>lambdaQuery()
                        .eq(LearningNote::getUserId, userId)).stream()
                .filter(item -> userId.equals(item.getUserId())).toList();
        List<PracticeSubmission> practices = practiceMapper.selectList(Wrappers.<PracticeSubmission>lambdaQuery()
                        .eq(PracticeSubmission::getUserId, userId)).stream()
                .filter(item -> userId.equals(item.getUserId())).toList();
        List<Work> works = workMapper.selectList(Wrappers.<Work>lambdaQuery()
                        .eq(Work::getUserId, userId)).stream()
                .filter(item -> userId.equals(item.getUserId())).toList();
        List<AiTask> aiTasks = taskMapper.selectList(Wrappers.<AiTask>lambdaQuery()
                        .eq(AiTask::getUserId, userId)
                        .eq(AiTask::getTaskType, "REVIEW")
                        .eq(AiTask::getStatus, AiTaskManager.SUCCESS)
                        .orderByDesc(AiTask::getId)).stream()
                .filter(item -> userId.equals(item.getUserId())).toList();

        List<Long> courseIds = progress.stream().map(LearningProgress::getCourseId).distinct().toList();
        List<CourseChapter> chapters = courseIds.isEmpty() ? List.of() : chapterMapper.selectList(
                Wrappers.<CourseChapter>lambdaQuery().in(CourseChapter::getCourseId, courseIds));
        Set<Long> ownWorkIds = works.stream().map(Work::getId).collect(Collectors.toSet());
        List<MasterWorkReview> masterReviews = ownWorkIds.isEmpty() ? List.of() : reviewMapper.selectList(
                        Wrappers.<MasterWorkReview>lambdaQuery().in(MasterWorkReview::getWorkId, ownWorkIds))
                .stream().filter(review -> ownWorkIds.contains(review.getWorkId())).toList();

        GrowthReportVO.LearningStats learning = learningStats(progress, chapters, notes.size(), practices.size());
        GrowthReportVO.WorkStats workStats = workStats(works);
        GrowthReportVO.AiStats aiStats = aiStats(aiTasks);
        GrowthReportVO.MasterReviewStats masterStats = masterStats(masterReviews);
        List<GrowthReportVO.MonthlyActivity> trend = trend(progress, notes, practices, works, aiTasks, masterReviews);
        List<String> suggestions = suggestions(learning, workStats, aiStats, masterStats);
        return new GrowthReportVO(LocalDateTime.now(), learning, workStats, aiStats, masterStats,
                trend, suggestions);
    }

    private GrowthReportVO.LearningStats learningStats(List<LearningProgress> progress,
                                                        List<CourseChapter> chapters,
                                                        int noteCount, int practiceCount) {
        List<Long> courseIds = progress.stream().map(LearningProgress::getCourseId).distinct().toList();
        Map<Long, Long> chapterTotals = chapters.stream().collect(Collectors.groupingBy(
                CourseChapter::getCourseId, Collectors.counting()));
        int completedCourses = 0;
        for (Long courseId : courseIds) {
            long total = chapterTotals.getOrDefault(courseId, 0L);
            long completed = progress.stream().filter(item -> courseId.equals(item.getCourseId())
                    && item.getCompletedAt() != null).count();
            if (total > 0 && completed >= total) {
                completedCourses++;
            }
        }
        int completedChapters = (int) progress.stream().filter(item -> item.getCompletedAt() != null).count();
        double completionRate = chapters.isEmpty() ? 0.0
                : round1(Math.min(100.0, completedChapters * 100.0 / chapters.size()));
        return new GrowthReportVO.LearningStats(courseIds.size(), completedCourses, progress.size(),
                completedChapters, chapters.size(), completionRate, noteCount, practiceCount);
    }

    private GrowthReportVO.WorkStats workStats(List<Work> works) {
        int exhibited = (int) works.stream().filter(work -> WorkService.STATUS_APPROVED.equals(work.getStatus())).count();
        double rate = works.isEmpty() ? 0.0 : round1(exhibited * 100.0 / works.size());
        return new GrowthReportVO.WorkStats(works.size(), exhibited, rate);
    }

    private GrowthReportVO.AiStats aiStats(List<AiTask> tasks) {
        List<Integer> scores = tasks.stream().map(task -> resultParser.parse(task.getResultJson()))
                .flatMap(java.util.Optional::stream).map(AiReviewResultParser.ParsedReview::totalScore).toList();
        Double average = scores.isEmpty() ? null
                : round1(scores.stream().mapToInt(Integer::intValue).average().orElse(0));
        Integer best = scores.isEmpty() ? null : scores.stream().mapToInt(Integer::intValue).max().orElse(0);
        return new GrowthReportVO.AiStats(scores.size(), average, best);
    }

    private GrowthReportVO.MasterReviewStats masterStats(List<MasterWorkReview> reviews) {
        List<Integer> scores = reviews.stream().map(MasterWorkReview::getTotalScore)
                .filter(java.util.Objects::nonNull).toList();
        Double average = scores.isEmpty() ? null
                : round1(scores.stream().mapToInt(Integer::intValue).average().orElse(0));
        return new GrowthReportVO.MasterReviewStats(scores.size(), average);
    }

    private List<GrowthReportVO.MonthlyActivity> trend(List<LearningProgress> progress,
                                                        List<LearningNote> notes,
                                                        List<PracticeSubmission> practices,
                                                        List<Work> works, List<AiTask> aiTasks,
                                                        List<MasterWorkReview> masterReviews) {
        YearMonth current = YearMonth.now();
        Map<YearMonth, MutableActivity> months = new LinkedHashMap<>();
        for (int offset = 5; offset >= 0; offset--) {
            months.put(current.minusMonths(offset), new MutableActivity());
        }
        for (LearningProgress item : progress) {
            add(months, firstNonNull(item.getUpdatedAt(), item.getCreatedAt()), ActivityType.LEARNING);
        }
        for (LearningNote item : notes) {
            add(months, item.getCreatedAt(), ActivityType.NOTE);
        }
        for (PracticeSubmission item : practices) {
            add(months, item.getCreatedAt(), ActivityType.PRACTICE);
        }
        for (Work item : works) {
            add(months, item.getCreatedAt(), ActivityType.WORK);
        }
        for (AiTask item : aiTasks) {
            add(months, firstNonNull(item.getFinishedAt(), item.getCreatedAt()), ActivityType.AI);
        }
        for (MasterWorkReview item : masterReviews) {
            add(months, firstNonNull(item.getUpdatedAt(), item.getCreatedAt()), ActivityType.MASTER_REVIEW);
        }
        return months.entrySet().stream().map(entry -> {
            MutableActivity item = entry.getValue();
            return new GrowthReportVO.MonthlyActivity(entry.getKey().toString(), item.learning, item.notes,
                    item.practices, item.works, item.aiReviews, item.masterReviews, item.total());
        }).toList();
    }

    private void add(Map<YearMonth, MutableActivity> months, LocalDateTime time, ActivityType type) {
        if (time == null) {
            return;
        }
        MutableActivity activity = months.get(YearMonth.from(time));
        if (activity != null) {
            activity.increment(type);
        }
    }

    private List<String> suggestions(GrowthReportVO.LearningStats learning,
                                     GrowthReportVO.WorkStats works,
                                     GrowthReportVO.AiStats ai,
                                     GrowthReportVO.MasterReviewStats masterReviews) {
        List<String> suggestions = new ArrayList<>();
        if (learning.courseCount() == 0) {
            suggestions.add("从一门已发布课程开始，完成首个章节。");
        } else if (learning.completedChapterCount() < learning.totalChapterCount()) {
            suggestions.add("继续完成尚未完成的课程章节，保持稳定的学习节奏。");
        }
        if (learning.startedChapterCount() > 0 && learning.noteCount() == 0) {
            suggestions.add("学习时记录关键工序与疑问，便于后续复盘。");
        }
        if (learning.practiceCount() == 0) {
            suggestions.add("完成一次章节练习，将课程知识应用到实际操作。");
        }
        if (works.totalCount() == 0) {
            suggestions.add("上传一件练习作品，积累可追踪的创作记录。");
        } else if (works.exhibitedCount() == 0) {
            suggestions.add("根据作品审核意见完善内容，争取首次公开展出。");
        }
        if (works.totalCount() > 0 && ai.reviewCount() == 0) {
            suggestions.add("为作品发起 AI 点评，利用分项结果定位下一步练习。");
        } else if (ai.averageScore() != null && ai.averageScore() < 60) {
            suggestions.add("结合 AI 点评中的低分维度进行针对性练习，并再次提交点评。");
        }
        if (works.exhibitedCount() > 0 && masterReviews.reviewCount() == 0) {
            suggestions.add("持续完善已展出作品，并关注后续传承人复核反馈。");
        } else if (masterReviews.averageScore() != null && masterReviews.averageScore() < 80) {
            suggestions.add("结合传承人复核意见，优先改进得分较低的维度。");
        }
        if (suggestions.isEmpty()) {
            suggestions.add("保持当前学习与创作节奏，定期复盘 AI 与传承人评分变化。");
        }
        return List.copyOf(suggestions);
    }

    private LocalDateTime firstNonNull(LocalDateTime first, LocalDateTime second) {
        return first == null ? second : first;
    }

    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private enum ActivityType { LEARNING, NOTE, PRACTICE, WORK, AI, MASTER_REVIEW }

    private static class MutableActivity {
        private int learning;
        private int notes;
        private int practices;
        private int works;
        private int aiReviews;
        private int masterReviews;

        private void increment(ActivityType type) {
            switch (type) {
                case LEARNING -> learning++;
                case NOTE -> notes++;
                case PRACTICE -> practices++;
                case WORK -> works++;
                case AI -> aiReviews++;
                case MASTER_REVIEW -> masterReviews++;
            }
        }

        private int total() {
            return learning + notes + practices + works + aiReviews + masterReviews;
        }
    }
}
