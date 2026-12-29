package com.chengyi.dto;

import java.time.LocalDateTime;

/**
 * 私信会话卡片
 */
public record ConversationVO(
        Long peerId,
        String peerNickname,
        String peerAvatar,
        String lastMessage,
        LocalDateTime lastMessageAt,
        long unreadCount
) {
}
