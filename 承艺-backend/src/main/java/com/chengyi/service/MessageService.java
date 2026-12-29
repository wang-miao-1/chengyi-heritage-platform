package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.dto.ConversationVO;
import com.chengyi.dto.MessageVO;
import com.chengyi.entity.PrivateMessage;
import com.chengyi.entity.User;
import com.chengyi.mapper.PrivateMessageMapper;
import com.chengyi.mapper.UserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 私信服务：会话列表、消息历史、发送、已读、未读数
 */
@Service
public class MessageService {

    private static final int MAX_CONTENT_LENGTH = 2000;

    private final PrivateMessageMapper messageMapper;
    private final UserMapper userMapper;

    public MessageService(PrivateMessageMapper messageMapper, UserMapper userMapper) {
        this.messageMapper = messageMapper;
        this.userMapper = userMapper;
    }

    @Transactional
    public MessageVO send(Long senderId, Long receiverId, String content) {
        if (receiverId == null || receiverId <= 0) {
            throw new BizException(400, "接收人 id 无效");
        }
        if (senderId.equals(receiverId)) {
            throw new BizException(400, "不能给自己发私信");
        }
        User receiver = userMapper.selectById(receiverId);
        if (receiver == null) {
            throw new BizException(404, "接收人不存在");
        }
        String text = content == null ? "" : content.trim();
        if (text.isEmpty()) {
            throw new BizException(400, "消息内容不能为空");
        }
        if (text.length() > MAX_CONTENT_LENGTH) {
            throw new BizException(400, "消息内容不能超过 " + MAX_CONTENT_LENGTH + " 字");
        }

        PrivateMessage msg = new PrivateMessage();
        msg.setSenderId(senderId);
        msg.setReceiverId(receiverId);
        msg.setContent(text);
        msg.setIsRead(0);
        msg.setSenderDeleted(0);
        msg.setReceiverDeleted(0);
        msg.setCreatedAt(LocalDateTime.now());
        messageMapper.insert(msg);
        return toVO(msg);
    }

    /** 当前用户与 peer 的消息历史（双方对对方可见的消息） */
    public List<MessageVO> history(Long currentUserId, Long peerId) {
        if (peerId == null || peerId <= 0) {
            throw new BizException(400, "对方 id 无效");
        }
        List<PrivateMessage> sent = messageMapper.selectList(Wrappers.<PrivateMessage>lambdaQuery()
                .eq(PrivateMessage::getSenderId, currentUserId)
                .eq(PrivateMessage::getReceiverId, peerId)
                .eq(PrivateMessage::getSenderDeleted, 0));
        List<PrivateMessage> received = messageMapper.selectList(Wrappers.<PrivateMessage>lambdaQuery()
                .eq(PrivateMessage::getSenderId, peerId)
                .eq(PrivateMessage::getReceiverId, currentUserId)
                .eq(PrivateMessage::getReceiverDeleted, 0));

        List<PrivateMessage> all = new ArrayList<>(sent.size() + received.size());
        all.addAll(sent);
        all.addAll(received);
        all.sort(Comparator.comparing(PrivateMessage::getId));
        return all.stream().map(this::toVO).toList();
    }

    /** 标记与 peer 的会话中收到的消息为已读 */
    @Transactional
    public void markAsRead(Long currentUserId, Long peerId) {
        messageMapper.update(null, Wrappers.<PrivateMessage>lambdaUpdate()
                .eq(PrivateMessage::getSenderId, peerId)
                .eq(PrivateMessage::getReceiverId, currentUserId)
                .eq(PrivateMessage::getIsRead, 0)
                .set(PrivateMessage::getIsRead, 1));
    }

    /** 会话列表：按最后一条消息时间倒序 */
    public List<ConversationVO> conversations(Long currentUserId) {
        List<PrivateMessage> sent = messageMapper.selectList(Wrappers.<PrivateMessage>lambdaQuery()
                .eq(PrivateMessage::getSenderId, currentUserId)
                .eq(PrivateMessage::getSenderDeleted, 0));
        List<PrivateMessage> received = messageMapper.selectList(Wrappers.<PrivateMessage>lambdaQuery()
                .eq(PrivateMessage::getReceiverId, currentUserId)
                .eq(PrivateMessage::getReceiverDeleted, 0));

        Map<Long, ConversationBuilder> map = new LinkedHashMap<>();
        for (PrivateMessage m : sent) {
            map.computeIfAbsent(m.getReceiverId(), k -> new ConversationBuilder())
                    .update(m, false);
        }
        for (PrivateMessage m : received) {
            map.computeIfAbsent(m.getSenderId(), k -> new ConversationBuilder())
                    .update(m, true);
        }

        return map.entrySet().stream()
                .map(e -> {
                    User peer = userMapper.selectById(e.getKey());
                    ConversationBuilder b = e.getValue();
                    return new ConversationVO(
                            e.getKey(),
                            peer == null ? "未知用户" : peer.getNickname(),
                            peer == null ? null : peer.getAvatarUrl(),
                            b.lastContent,
                            b.lastAt,
                            b.unreadCount);
                })
                .sorted(Comparator.comparing(ConversationVO::lastMessageAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    public long unreadCount(Long userId) {
        Long count = messageMapper.selectCount(Wrappers.<PrivateMessage>lambdaQuery()
                .eq(PrivateMessage::getReceiverId, userId)
                .eq(PrivateMessage::getReceiverDeleted, 0)
                .eq(PrivateMessage::getIsRead, 0));
        return count == null ? 0L : count;
    }

    @Transactional
    public void deleteConversation(Long currentUserId, Long peerId) {
        messageMapper.update(null, Wrappers.<PrivateMessage>lambdaUpdate()
                .eq(PrivateMessage::getSenderId, currentUserId)
                .eq(PrivateMessage::getReceiverId, peerId)
                .set(PrivateMessage::getSenderDeleted, 1));
        messageMapper.update(null, Wrappers.<PrivateMessage>lambdaUpdate()
                .eq(PrivateMessage::getSenderId, peerId)
                .eq(PrivateMessage::getReceiverId, currentUserId)
                .set(PrivateMessage::getReceiverDeleted, 1));
    }

    private MessageVO toVO(PrivateMessage m) {
        return new MessageVO(m.getId(), m.getSenderId(), m.getReceiverId(), m.getContent(),
                m.getIsRead() != null && m.getIsRead() == 1, m.getCreatedAt());
    }

    private static class ConversationBuilder {
        String lastContent;
        LocalDateTime lastAt;
        long unreadCount;

        void update(PrivateMessage m, boolean incoming) {
            if (lastAt == null || (m.getCreatedAt() != null && m.getCreatedAt().isAfter(lastAt))) {
                lastContent = m.getContent();
                lastAt = m.getCreatedAt();
            }
            if (incoming && (m.getIsRead() == null || m.getIsRead() == 0)) {
                unreadCount++;
            }
        }
    }
}
