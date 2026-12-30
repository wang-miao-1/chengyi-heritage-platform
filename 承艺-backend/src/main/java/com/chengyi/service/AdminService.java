package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chengyi.common.BizException;
import com.chengyi.dto.AdminStats;
import com.chengyi.dto.AdminUserVO;
import com.chengyi.dto.PageResult;
import com.chengyi.entity.AiTask;
import com.chengyi.entity.User;
import com.chengyi.entity.Work;
import com.chengyi.mapper.AiTaskMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.mapper.WorkMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * AdminService —— 后台统计 & 用户管理
 */
@Service
public class AdminService {

    private static final Set<String> ALLOWED_ROLES = Set.of("MASTER", "LEARNER", "ADMIN");
    private static final Set<String> ALLOWED_STATUS = Set.of("ACTIVE", "INACTIVE");

    private final UserMapper userMapper;
    private final WorkMapper workMapper;
    private final AiTaskMapper aiTaskMapper;

    public AdminService(UserMapper userMapper, WorkMapper workMapper, AiTaskMapper aiTaskMapper) {
        this.userMapper = userMapper;
        this.workMapper = workMapper;
        this.aiTaskMapper = aiTaskMapper;
    }

    public AdminStats stats() {
        long userCount = userMapper.selectCount(null);
        long workCount = workMapper.selectCount(null);
        long approvedCount = workMapper.selectCount(Wrappers.<Work>lambdaQuery()
                .eq(Work::getStatus, WorkService.STATUS_APPROVED));
        long pendingCount = workMapper.selectCount(Wrappers.<Work>lambdaQuery()
                .eq(Work::getStatus, WorkService.STATUS_PENDING));
        long aiTaskCount = aiTaskMapper.selectCount(null);
        long aiSuccessCount = aiTaskMapper.selectCount(Wrappers.<AiTask>lambdaQuery()
                .eq(AiTask::getStatus, "SUCCESS"));
        return new AdminStats(userCount, workCount, approvedCount, pendingCount,
                aiTaskCount, aiSuccessCount);
    }

    /** 用户分页列表，按 createdAt 倒序（仅返回脱敏 VO） */
    public PageResult<AdminUserVO> userPage(int page, int size) {
        Page<User> pager = new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 100));
        Page<User> result = userMapper.selectPage(pager, Wrappers.<User>lambdaQuery()
                .orderByDesc(User::getCreatedAt));
        List<AdminUserVO> records = result.getRecords().stream()
                .map(u -> new AdminUserVO(
                        u.getId(),
                        u.getPhone(),
                        u.getNickname(),
                        u.getRole(),
                        u.getStatus(),
                        u.getAvatarUrl(),
                        u.getPoints(),
                        u.getLevel(),
                        u.getCreatedAt()))
                .toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /** 修改用户角色 */
    @Transactional
    public void updateRole(Long userId, String role) {
        if (!ALLOWED_ROLES.contains(role)) {
            throw new BizException(400, "非法角色，允许值：MASTER / LEARNER / ADMIN");
        }
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(404, "用户不存在");
        }
        boolean changed = !role.equals(user.getRole());
        if (changed) {
            user.setRole(role);
        }
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        if (changed) {
            invalidateTokens(userId);
        }
    }

    /** 修改用户状态 */
    @Transactional
    public void updateStatus(Long userId, String status) {
        if (!ALLOWED_STATUS.contains(status)) {
            throw new BizException(400, "非法状态，允许值：ACTIVE / INACTIVE");
        }
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(404, "用户不存在");
        }
        boolean changed = !status.equals(user.getStatus());
        if (changed) {
            user.setStatus(status);
        }
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        if (changed) {
            invalidateTokens(userId);
        }
    }

    private void invalidateTokens(Long userId) {
        userMapper.update(null, Wrappers.<User>lambdaUpdate()
                .eq(User::getId, userId)
                .setSql("token_version = token_version + 1"));
    }
}
