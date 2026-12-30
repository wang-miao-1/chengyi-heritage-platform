package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.dto.BadgeVO;
import com.chengyi.dto.PointLogVO;
import com.chengyi.dto.PointsOverviewVO;
import com.chengyi.entity.User;
import com.chengyi.entity.UserBadge;
import com.chengyi.entity.UserPointLog;
import com.chengyi.mapper.UserBadgeMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.mapper.UserPointLogMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 积分与勋章服务
 * 积分通过原子 SQL 更新避免并发覆盖；等级按积分区间计算；勋章按条件自动发放。
 */
@Service
public class PointsService {

    /** 等级阈值：达到对应积分即升级 */
    private static final int[] LEVEL_THRESHOLDS = {0, 100, 300, 700, 1500, 3000, 6000, 12000, 25000, 50000};
    private static final int MAX_LEVEL = 10;

    /** 内置勋章定义：code -> (名称, 描述, 图标) */
    private static final Map<String, String[]> BADGE_DEFS = new LinkedHashMap<>();

    static {
        BADGE_DEFS.put("NEWCOMER", new String[]{"初入艺林", "首次登录承艺平台", "seed"});
        BADGE_DEFS.put("FIRST_POST", new String[]{"笔下生花", "发布第一条社区动态", "pen"});
        BADGE_DEFS.put("FIRST_WORK", new String[]{"匠心初现", "上传第一件作品", "work"});
        BADGE_DEFS.put("FIRST_QUESTION", new String[]{"敏而好学", "提出第一个问题", "question"});
        BADGE_DEFS.put("FIRST_ANSWER", new String[]{"答疑解惑", "回答第一个问题", "answer"});
        BADGE_DEFS.put("FOLLOWER_10", new String[]{"小有名气", "粉丝数达到 10 人", "star"});
        BADGE_DEFS.put("FOLLOWER_50", new String[]{"声名远播", "粉丝数达到 50 人", "star"});
        BADGE_DEFS.put("POINTS_1000", new String[]{"勤学不辍", "积分累计达到 1000", "medal"});
        BADGE_DEFS.put("REWARD_GIVER", new String[]{"慷慨解囊", "首次打赏他人作品", "gift"});
        BADGE_DEFS.put("CHECKIN_7", new String[]{"七日不辍", "连续签到 7 天", "calendar"});
    }

    private final UserMapper userMapper;
    private final UserPointLogMapper pointLogMapper;
    private final UserBadgeMapper badgeMapper;

    public PointsService(UserMapper userMapper, UserPointLogMapper pointLogMapper, UserBadgeMapper badgeMapper) {
        this.userMapper = userMapper;
        this.pointLogMapper = pointLogMapper;
        this.badgeMapper = badgeMapper;
    }

    /** 增加积分并记录；负 points 表示扣减（如打赏）。 */
    @Transactional
    public int addPoints(Long userId, int points, String reason, String sourceType, Long sourceId) {
        if (points == 0) {
            throw new BizException(400, "积分变动不能为 0");
        }
        String reasonText = reason == null ? "" : reason.trim();
        if (reasonText.isEmpty() || reasonText.length() > 200) {
            throw new BizException(400, "积分原因须为 1~200 字");
        }
        User user = userMapper.lockById(userId);
        if (user == null) {
            throw new BizException(404, "用户不存在");
        }

        // 原子更新积分：扣减时通过行锁 + 条件更新双重约束，杜绝并发扣成负分
        if (points < 0) {
            int current = user.getPoints() == null ? 0 : user.getPoints();
            if (current + points < 0) {
                throw new BizException(400, "积分不足");
            }
            int updated = userMapper.update(null, Wrappers.<User>lambdaUpdate()
                    .eq(User::getId, userId)
                    .ge(User::getPoints, -points)
                    .setSql("points = points + " + points));
            if (updated != 1) {
                throw new BizException(400, "积分不足");
            }
        } else {
            userMapper.update(null, Wrappers.<User>lambdaUpdate()
                    .eq(User::getId, userId)
                    .setSql("points = points + " + points));
        }

        UserPointLog log = new UserPointLog();
        log.setUserId(userId);
        log.setPoints(points);
        log.setReason(reasonText);
        log.setSourceType(sourceType);
        log.setSourceId(sourceId);
        log.setCreatedAt(LocalDateTime.now());
        pointLogMapper.insert(log);

        // 重新计算等级
        recalcLevel(userId);

        // 发放积分类勋章
        User after = userMapper.selectById(userId);
        int total = after.getPoints() == null ? 0 : after.getPoints();
        if (total >= 1000) grantBadge(userId, "POINTS_1000");

        return total;
    }

    /** 发放勋章，重复发放静默忽略 */
    @Transactional
    public void grantBadge(Long userId, String badgeCode) {
        if (!BADGE_DEFS.containsKey(badgeCode)) {
            return;
        }
        UserBadge badge = new UserBadge();
        badge.setUserId(userId);
        badge.setBadgeCode(badgeCode);
        badge.setEarnedAt(LocalDateTime.now());
        try {
            badgeMapper.insert(badge);
        } catch (DuplicateKeyException ignored) {
            // 已拥有该勋章
        }
    }

    public PointsOverviewVO overview(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(404, "用户不存在");
        }
        int points = user.getPoints() == null ? 0 : user.getPoints();
        int level = user.getLevel() == null ? 1 : user.getLevel();
        int currentLevelPoints = LEVEL_THRESHOLDS[level - 1];
        int nextLevelPoints = level >= MAX_LEVEL ? currentLevelPoints : LEVEL_THRESHOLDS[level];
        int progress = level >= MAX_LEVEL ? 100
                : (int) Math.min(100, Math.round((points - currentLevelPoints) * 100.0 / (nextLevelPoints - currentLevelPoints)));

        List<BadgeVO> badges = badges(userId);
        return new PointsOverviewVO(points, level, progress, nextLevelPoints, currentLevelPoints, badges);
    }

    public List<BadgeVO> badges(Long userId) {
        List<UserBadge> owned = badgeMapper.selectList(Wrappers.<UserBadge>lambdaQuery()
                .eq(UserBadge::getUserId, userId));
        Map<String, LocalDateTime> earnedMap = new LinkedHashMap<>();
        for (UserBadge b : owned) {
            earnedMap.put(b.getBadgeCode(), b.getEarnedAt());
        }
        List<BadgeVO> result = new ArrayList<>();
        for (Map.Entry<String, String[]> entry : BADGE_DEFS.entrySet()) {
            String[] def = entry.getValue();
            result.add(new BadgeVO(entry.getKey(), def[0], def[1], def[2], earnedMap.get(entry.getKey())));
        }
        return result;
    }

    public List<PointLogVO> logs(Long userId) {
        List<UserPointLog> logs = pointLogMapper.selectList(Wrappers.<UserPointLog>lambdaQuery()
                .eq(UserPointLog::getUserId, userId)
                .orderByDesc(UserPointLog::getId));
        return logs.stream()
                .map(l -> new PointLogVO(l.getId(), l.getPoints(), l.getReason(),
                        l.getSourceType(), l.getSourceId(), l.getCreatedAt()))
                .toList();
    }

    public int levelForPoints(int points) {
        int level = 1;
        for (int i = 0; i < LEVEL_THRESHOLDS.length; i++) {
            if (points >= LEVEL_THRESHOLDS[i]) {
                level = i + 1;
            }
        }
        return Math.min(level, MAX_LEVEL);
    }

    private void recalcLevel(Long userId) {
        User user = userMapper.selectById(userId);
        int points = user.getPoints() == null ? 0 : user.getPoints();
        int level = levelForPoints(points);
        if (user.getLevel() == null || user.getLevel() != level) {
            userMapper.update(null, Wrappers.<User>lambdaUpdate()
                    .eq(User::getId, userId)
                    .set(User::getLevel, level));
        }
    }
}
