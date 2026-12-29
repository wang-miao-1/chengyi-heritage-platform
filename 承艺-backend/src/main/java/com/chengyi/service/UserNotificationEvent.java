package com.chengyi.service;

/**
 * 业务事务提交后发送站内通知的事件，避免通知写入失败回滚核心业务。
 */
public record UserNotificationEvent(
        Long userId,
        String type,
        String title,
        String content,
        String targetType,
        Long targetId
) {
}
