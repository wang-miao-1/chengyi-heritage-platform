package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.CreateCommentRequest;
import com.chengyi.entity.Comment;
import com.chengyi.security.PublicApi;
import com.chengyi.security.UserContext;
import com.chengyi.service.CommentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * CommentController —— 评论/回复接口
 */
@Tag(name = "评论")
@RestController
@RequestMapping("/comments")
public class CommentController {

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @PublicApi
    @Operation(summary = "列出某对象下的评论")
    @GetMapping
    public Result<List<Comment>> list(
            @RequestParam String targetType,
            @RequestParam Long targetId) {
        return Result.ok(commentService.list(targetType, targetId));
    }

    @Operation(summary = "发表评论/回复")
    @PostMapping
    public Result<Comment> create(@Valid @RequestBody CreateCommentRequest request) {
        return Result.ok(commentService.create(
                UserContext.require().id(),
                request.targetType(), request.targetId(),
                request.parentId(), request.replyToUserId(),
                request.content()));
    }

    @Operation(summary = "删除评论（作者或管理员）")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        commentService.delete(id, UserContext.require());
        return Result.ok();
    }
}
