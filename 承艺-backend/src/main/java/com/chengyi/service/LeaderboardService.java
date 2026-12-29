package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.dto.LeaderboardEntryVO;
import com.chengyi.entity.FollowRecord;
import com.chengyi.entity.User;
import com.chengyi.entity.Work;
import com.chengyi.mapper.FollowRecordMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.mapper.WorkMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 排行榜服务：积分榜、作品榜、粉丝榜。
 */
@Service
public class LeaderboardService {

    private final UserMapper userMapper;
    private final WorkMapper workMapper;
    private final FollowRecordMapper followRecordMapper;

    public LeaderboardService(UserMapper userMapper, WorkMapper workMapper,
                              FollowRecordMapper followRecordMapper) {
        this.userMapper = userMapper;
        this.workMapper = workMapper;
        this.followRecordMapper = followRecordMapper;
    }

    /** 积分榜 */
    public List<LeaderboardEntryVO> points(int limit) {
        List<User> users = userMapper.selectList(Wrappers.<User>lambdaQuery()
                .orderByDesc(User::getPoints)
                .orderByAsc(User::getId)
                .last("LIMIT " + clamp(limit)));
        List<LeaderboardEntryVO> result = new ArrayList<>();
        int rank = 1;
        for (User u : users) {
            result.add(new LeaderboardEntryVO(rank++, u.getId(), u.getNickname(), u.getAvatarUrl(),
                    u.getLevel(), u.getPoints() == null ? 0 : u.getPoints()));
        }
        return result;
    }

    /** 作品榜：按审核通过的作品数量排序 */
    public List<LeaderboardEntryVO> works(int limit) {
        List<Work> works = workMapper.selectList(Wrappers.<Work>lambdaQuery()
                .eq(Work::getStatus, WorkService.STATUS_APPROVED)
                .select(Work::getUserId));
        Map<Long, Long> counts = new HashMap<>();
        for (Work w : works) {
            if (w.getUserId() != null) {
                counts.merge(w.getUserId(), 1L, Long::sum);
            }
        }
        return toRanking(counts, limit);
    }

    /** 粉丝榜：按被关注数量排序 */
    public List<LeaderboardEntryVO> followers(int limit) {
        List<FollowRecord> records = followRecordMapper.selectList(Wrappers.<FollowRecord>lambdaQuery()
                .select(FollowRecord::getFollowingId));
        Map<Long, Long> counts = new HashMap<>();
        for (FollowRecord r : records) {
            if (r.getFollowingId() != null) {
                counts.merge(r.getFollowingId(), 1L, Long::sum);
            }
        }
        return toRanking(counts, limit);
    }

    private List<LeaderboardEntryVO> toRanking(Map<Long, Long> counts, int limit) {
        List<Map.Entry<Long, Long>> sorted = new ArrayList<>(counts.entrySet());
        sorted.sort(Map.Entry.<Long, Long>comparingByValue(Comparator.reverseOrder())
                .thenComparing(Map.Entry.comparingByKey()));
        List<LeaderboardEntryVO> result = new ArrayList<>();
        int rank = 1;
        for (Map.Entry<Long, Long> entry : sorted) {
            if (result.size() >= clamp(limit)) break;
            User user = userMapper.selectById(entry.getKey());
            if (user == null) continue;
            result.add(new LeaderboardEntryVO(rank++, user.getId(), user.getNickname(),
                    user.getAvatarUrl(), user.getLevel(), entry.getValue()));
        }
        return result;
    }

    private int clamp(int limit) {
        return Math.max(1, Math.min(limit, 50));
    }
}
