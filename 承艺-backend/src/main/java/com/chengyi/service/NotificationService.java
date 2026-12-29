package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chengyi.common.BizException;
import com.chengyi.dto.NotificationUnreadCountVO;
import com.chengyi.dto.NotificationVO;
import com.chengyi.dto.PageResult;
import com.chengyi.entity.Notification;
import com.chengyi.mapper.NotificationMapper;
import com.chengyi.mapper.UserMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class NotificationService {

    public static final String TYPE_SYSTEM = "SYSTEM";
    public static final String TYPE_AUDIT = "AUDIT";
    public static final String TYPE_BOOKING = "BOOKING";
    public static final String TYPE_COMMENT = "COMMENT";
    public static final String TYPE_MASTER_REVIEW = "MASTER_REVIEW";
    public static final String TYPE_REPORT = "REPORT";
    public static final String TYPE_APPEAL = "APPEAL";

    private static final Set<String> SUPPORTED_TYPES = Set.of(
            TYPE_SYSTEM, TYPE_AUDIT, TYPE_BOOKING, TYPE_COMMENT, TYPE_MASTER_REVIEW, TYPE_REPORT, TYPE_APPEAL);

    private final NotificationMapper notificationMapper;
    private final UserMapper userMapper;

    public NotificationService(NotificationMapper notificationMapper, UserMapper userMapper) {
        this.notificationMapper = notificationMapper;
        this.userMapper = userMapper;
    }

    /**
     * 供各业务事件发送通知。调用方负责提供接收人并判断是否需要避免自通知。
     */
    public Notification send(Long userId, String type, String title, String content,
                             String targetType, Long targetId) {
        if (userId == null || userId <= 0) {
            throw new BizException(400, "通知接收人 id 必须为正数");
        }
        if (userMapper.selectById(userId) == null) {
            throw new BizException(404, "通知接收人不存在");
        }

        String normalizedType = normalizeType(type);
        String checkedTitle = requiredText(title, "通知标题", 120);
        String checkedContent = requiredText(content, "通知内容", 5000);
        String normalizedTargetType = optionalTargetType(targetType);
        if ((normalizedTargetType == null) != (targetId == null)) {
            throw new BizException(400, "业务对象类型和 id 必须同时提供");
        }
        if (targetId != null && targetId <= 0) {
            throw new BizException(400, "业务对象 id 必须为正数");
        }

        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setType(normalizedType);
        notification.setTitle(checkedTitle);
        notification.setContent(checkedContent);
        notification.setTargetType(normalizedTargetType);
        notification.setTargetId(targetId);
        notification.setCreatedAt(LocalDateTime.now());
        notificationMapper.insert(notification);
        return notification;
    }

    public PageResult<NotificationVO> page(Long userId, int page, int size) {
        Page<Notification> pager = new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 100));
        Page<Notification> result = notificationMapper.selectPage(pager,
                Wrappers.<Notification>lambdaQuery()
                        .eq(Notification::getUserId, userId)
                        .orderByDesc(Notification::getId));
        List<NotificationVO> records = result.getRecords().stream().map(this::toVO).toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    public NotificationUnreadCountVO unreadCount(Long userId) {
        Long count = notificationMapper.selectCount(Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getUserId, userId)
                .isNull(Notification::getReadAt));
        return new NotificationUnreadCountVO(count == null ? 0 : count);
    }

    public NotificationVO markRead(Long userId, Long notificationId) {
        Notification notification = notificationMapper.selectById(notificationId);
        if (notification == null || !userId.equals(notification.getUserId())) {
            throw new BizException(404, "通知不存在");
        }
        if (notification.getReadAt() == null) {
            LocalDateTime now = LocalDateTime.now();
            notificationMapper.update(null, Wrappers.<Notification>lambdaUpdate()
                    .eq(Notification::getId, notificationId)
                    .eq(Notification::getUserId, userId)
                    .isNull(Notification::getReadAt)
                    .set(Notification::getReadAt, now));
            notification.setReadAt(now);
        }
        return toVO(notification);
    }

    public void markAllRead(Long userId) {
        notificationMapper.update(null, Wrappers.<Notification>lambdaUpdate()
                .eq(Notification::getUserId, userId)
                .isNull(Notification::getReadAt)
                .set(Notification::getReadAt, LocalDateTime.now()));
    }

    private String normalizeType(String type) {
        String value = requiredText(type, "通知类型", 32).toUpperCase(Locale.ROOT);
        if (!SUPPORTED_TYPES.contains(value)) {
            throw new BizException(400, "不支持的通知类型");
        }
        return value;
    }

    private String optionalTargetType(String targetType) {
        if (targetType == null || targetType.isBlank()) {
            return null;
        }
        return requiredText(targetType, "业务对象类型", 32).toUpperCase(Locale.ROOT);
    }

    private String requiredText(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new BizException(400, field + "不能为空");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BizException(400, field + "长度不能超过 " + maxLength + " 个字符");
        }
        return trimmed;
    }

    private NotificationVO toVO(Notification notification) {
        return new NotificationVO(notification.getId(), notification.getType(), notification.getTitle(),
                notification.getContent(), notification.getTargetType(), notification.getTargetId(),
                notification.getReadAt(), notification.getCreatedAt());
    }
}
