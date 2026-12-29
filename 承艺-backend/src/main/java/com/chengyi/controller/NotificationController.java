package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.NotificationUnreadCountVO;
import com.chengyi.dto.NotificationVO;
import com.chengyi.dto.PageResult;
import com.chengyi.security.UserContext;
import com.chengyi.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "站内通知")
@Validated
@RestController
@RequestMapping("/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Operation(summary = "当前用户通知分页")
    @GetMapping
    public Result<PageResult<NotificationVO>> page(
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return Result.ok(notificationService.page(UserContext.require().id(), page, size));
    }

    @Operation(summary = "当前用户未读通知数")
    @GetMapping("/unread-count")
    public Result<NotificationUnreadCountVO> unreadCount() {
        return Result.ok(notificationService.unreadCount(UserContext.require().id()));
    }

    @Operation(summary = "将当前用户的一条通知标记为已读")
    @PutMapping("/{id}/read")
    public Result<NotificationVO> markRead(@PathVariable @Positive Long id) {
        return Result.ok(notificationService.markRead(UserContext.require().id(), id));
    }

    @Operation(summary = "将当前用户全部通知标记为已读")
    @PutMapping("/read-all")
    public Result<Void> markAllRead() {
        notificationService.markAllRead(UserContext.require().id());
        return Result.ok();
    }
}
