package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.ConversationVO;
import com.chengyi.dto.MessageVO;
import com.chengyi.dto.SendMessageRequest;
import com.chengyi.security.UserContext;
import com.chengyi.service.MessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 私信 */
@Tag(name = "私信")
@RestController
@RequestMapping("/messages")
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    @Operation(summary = "发送私信")
    @PostMapping
    public Result<MessageVO> send(@Valid @RequestBody SendMessageRequest request) {
        return Result.ok(messageService.send(UserContext.require().id(), request.receiverId(), request.content()));
    }

    @Operation(summary = "会话列表")
    @GetMapping("/conversations")
    public Result<List<ConversationVO>> conversations() {
        return Result.ok(messageService.conversations(UserContext.require().id()));
    }

    @Operation(summary = "与某人的消息历史")
    @GetMapping("/{peerId}")
    public Result<List<MessageVO>> history(@PathVariable Long peerId) {
        return Result.ok(messageService.history(UserContext.require().id(), peerId));
    }

    @Operation(summary = "标记与某人的会话为已读")
    @PutMapping("/{peerId}/read")
    public Result<Void> markAsRead(@PathVariable Long peerId) {
        messageService.markAsRead(UserContext.require().id(), peerId);
        return Result.ok();
    }

    @Operation(summary = "未读私信总数")
    @GetMapping("/unread-count")
    public Result<Long> unreadCount() {
        return Result.ok(messageService.unreadCount(UserContext.require().id()));
    }

    @Operation(summary = "删除与某人的会话（仅对自己隐藏）")
    @DeleteMapping("/{peerId}")
    public Result<Void> deleteConversation(@PathVariable Long peerId) {
        messageService.deleteConversation(UserContext.require().id(), peerId);
        return Result.ok();
    }
}
