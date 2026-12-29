package com.chengyi.service;

import com.chengyi.common.BizException;
import com.chengyi.dto.LearningDashboardVO;
import com.chengyi.dto.PageResult;
import com.chengyi.dto.PortfolioBadgeVO;
import com.chengyi.dto.PortfolioStatsVO;
import com.chengyi.dto.PortfolioVO;
import com.chengyi.dto.PublicAuthorVO;
import com.chengyi.dto.WorkVO;
import com.chengyi.entity.User;
import com.chengyi.entity.Work;
import com.chengyi.mapper.UserMapper;
import com.chengyi.mapper.WorkMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** 公开成长档案：只汇总已展出作品与学习统计，不暴露手机号等隐私。 */
@Service
public class PortfolioService {
    private final UserMapper userMapper;
    private final WorkMapper workMapper;
    private final WorkService workService;
    private final CourseService courseService;

    public PortfolioService(UserMapper userMapper, WorkMapper workMapper,
                            WorkService workService, CourseService courseService) {
        this.userMapper = userMapper;
        this.workMapper = workMapper;
        this.workService = workService;
        this.courseService = courseService;
    }

    public PortfolioVO portfolio(Long userId, int page, int size) {
        User user = userMapper.selectById(userId);
        if (user == null || "INACTIVE".equals(user.getStatus())) {
            throw new BizException(404, "用户不存在");
        }
        List<Work> works = workMapper.selectList(Wrappers.<Work>lambdaQuery()
                .select(Work::getId, Work::getLikeCount, Work::getAiScore, Work::getCourseId)
                .eq(Work::getUserId, userId)
                .eq(Work::getStatus, WorkService.STATUS_APPROVED));
        long totalLikes = works.stream().mapToLong(work -> work.getLikeCount() == null ? 0 : work.getLikeCount()).sum();
        List<Integer> scores = works.stream().map(Work::getAiScore).filter(Objects::nonNull).toList();
        int bestScore = scores.stream().mapToInt(Integer::intValue).max().orElse(0);
        int avgScore = scores.isEmpty() ? 0
                : (int) Math.round(scores.stream().mapToInt(Integer::intValue).average().orElse(0));
        long distinctCourses = works.stream().map(Work::getCourseId).filter(Objects::nonNull).distinct().count();
        LearningDashboardVO dashboard = courseService.dashboard(userId);
        PortfolioStatsVO stats = new PortfolioStatsVO(works.size(), totalLikes, avgScore, bestScore,
                scores.size(), dashboard.completedChapterCount(), dashboard.completedCourseCount(), distinctCourses);
        return new PortfolioVO(
                new PublicAuthorVO(user.getId(), user.getNickname(), user.getAvatarUrl(), user.getBio(), user.getRole()),
                user.getCreatedAt(), stats, badges(stats), workService.approvedByOwner(userId, page, size));
    }

    public PageResult<WorkVO> works(Long userId, int page, int size) {
        User user = userMapper.selectById(userId);
        if (user == null || "INACTIVE".equals(user.getStatus())) {
            throw new BizException(404, "用户不存在");
        }
        return workService.approvedByOwner(userId, page, size);
    }

    private List<PortfolioBadgeVO> badges(PortfolioStatsVO stats) {
        List<PortfolioBadgeVO> badges = new ArrayList<>();
        badges.add(badge("FIRST_WORK", "初执针刀", "展出第一件作品", stats.approvedWorks(), 1));
        badges.add(badge("FIVE_WORKS", "五作有成", "累计展出五件作品", stats.approvedWorks(), 5));
        badges.add(badge("HIGH_SCORE", "四维高分", "AI 点评达到 85 分", stats.bestAiScore(), 85));
        badges.add(badge("AI_REVIEW", "AI 自评", "完成一次 AI 点评", stats.aiReviewedWorks(), 1));
        badges.add(badge("LEARNER", "学有所成", "完整学完一门课程", stats.completedCourses(), 1));
        badges.add(badge("EXPLORER", "跨界研习", "作品来自两门不同课程", stats.distinctCourses(), 2));
        return badges;
    }

    private PortfolioBadgeVO badge(String key, String title, String description, long current, long target) {
        boolean earned = current >= target;
        int progress = target <= 0 ? 100 : (int) Math.min(100, Math.round(current * 100.0 / target));
        return new PortfolioBadgeVO(key, title, description, earned, progress, current, target);
    }
}
