package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.dto.FollowStatsVO;
import com.chengyi.dto.FollowUserVO;
import com.chengyi.entity.FollowRecord;
import com.chengyi.entity.User;
import com.chengyi.mapper.FollowRecordMapper;
import com.chengyi.mapper.UserMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 关注与粉丝服务
 */
@Service
public class FollowService {

    private final FollowRecordMapper followRecordMapper;
    private final UserMapper userMapper;

    public FollowService(FollowRecordMapper followRecordMapper, UserMapper userMapper) {
        this.followRecordMapper = followRecordMapper;
        this.userMapper = userMapper;
    }

    /** 切换关注：不能关注自己；并发重复插入按已关注幂等返回。 */
    @Transactional
    public FollowStatsVO toggleFollow(Long followerId, Long followingId) {
        if (followingId == null || followingId <= 0) {
            throw new BizException(400, "被关注用户 id 无效");
        }
        if (followerId.equals(followingId)) {
            throw new BizException(400, "不能关注自己");
        }
        User target = userMapper.selectById(followingId);
        if (target == null) {
            throw new BizException(404, "用户不存在");
        }

        FollowRecord existing = followRecordMapper.selectOne(Wrappers.<FollowRecord>lambdaQuery()
                .eq(FollowRecord::getFollowerId, followerId)
                .eq(FollowRecord::getFollowingId, followingId)
                .last("LIMIT 1"));

        if (existing != null) {
            followRecordMapper.deleteById(existing.getId());
        } else {
            FollowRecord record = new FollowRecord();
            record.setFollowerId(followerId);
            record.setFollowingId(followingId);
            record.setCreatedAt(java.time.LocalDateTime.now());
            try {
                followRecordMapper.insert(record);
            } catch (DuplicateKeyException ignored) {
                // 并发已插入
            }
        }
        return stats(followerId, followingId);
    }

    public FollowStatsVO stats(Long currentUserId, Long targetUserId) {
        long followers = count(followRecordMapper.selectCount(Wrappers.<FollowRecord>lambdaQuery()
                .eq(FollowRecord::getFollowingId, targetUserId)));
        long following = count(followRecordMapper.selectCount(Wrappers.<FollowRecord>lambdaQuery()
                .eq(FollowRecord::getFollowerId, targetUserId)));
        boolean isFollowing = currentUserId != null && followRecordMapper.selectCount(Wrappers.<FollowRecord>lambdaQuery()
                .eq(FollowRecord::getFollowerId, currentUserId)
                .eq(FollowRecord::getFollowingId, targetUserId)) > 0;
        return new FollowStatsVO(followers, following, isFollowing);
    }

    public boolean isFollowing(Long followerId, Long followingId) {
        if (followerId == null) return false;
        return followRecordMapper.selectCount(Wrappers.<FollowRecord>lambdaQuery()
                .eq(FollowRecord::getFollowerId, followerId)
                .eq(FollowRecord::getFollowingId, followingId)) > 0;
    }

    /** 某用户的粉丝列表（关注他的人） */
    public List<FollowUserVO> followers(Long targetUserId) {
        List<FollowRecord> records = followRecordMapper.selectList(Wrappers.<FollowRecord>lambdaQuery()
                .eq(FollowRecord::getFollowingId, targetUserId)
                .orderByDesc(FollowRecord::getId));
        return records.stream()
                .map(r -> toVO(r.getFollowerId(), r.getCreatedAt()))
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    /** 某用户关注的人 */
    public List<FollowUserVO> following(Long targetUserId) {
        List<FollowRecord> records = followRecordMapper.selectList(Wrappers.<FollowRecord>lambdaQuery()
                .eq(FollowRecord::getFollowerId, targetUserId)
                .orderByDesc(FollowRecord::getId));
        return records.stream()
                .map(r -> toVO(r.getFollowingId(), r.getCreatedAt()))
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    /** 当前用户关注的人的 id 列表，用于动态时间线过滤 */
    public List<Long> followingIds(Long userId) {
        return followRecordMapper.selectList(Wrappers.<FollowRecord>lambdaQuery()
                        .eq(FollowRecord::getFollowerId, userId)
                        .select(FollowRecord::getFollowingId))
                .stream()
                .map(FollowRecord::getFollowingId)
                .toList();
    }

    private FollowUserVO toVO(Long userId, java.time.LocalDateTime followedAt) {
        User user = userMapper.selectById(userId);
        if (user == null) return null;
        return new FollowUserVO(user.getId(), user.getNickname(), user.getAvatarUrl(),
                user.getBio(), user.getRole(), followedAt);
    }

    private long count(Long value) {
        return value == null ? 0L : value;
    }
}
