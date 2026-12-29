package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.CreatePostRequest;
import com.chengyi.dto.PageResult;
import com.chengyi.dto.PostVO;
import com.chengyi.dto.TopicVO;
import com.chengyi.security.PublicApi;
import com.chengyi.security.UserContext;
import com.chengyi.service.PostService;
import com.chengyi.service.VisitStatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "社区动态")
@Validated
@RestController
@RequestMapping("/posts")
public class PostController {

    private final PostService postService;
    private final VisitStatsService visitStatsService;

    public PostController(PostService postService, VisitStatsService visitStatsService) {
        this.postService = postService;
        this.visitStatsService = visitStatsService;
    }

    @PublicApi
    @Operation(summary = "公开社区 feed，支持话题与关键词筛选")
    @GetMapping
    public Result<PageResult<PostVO>> feed(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String topic,
            @RequestParam(required = false) String keyword) {
        return Result.ok(postService.feed(page, size, topic, keyword));
    }

    @PublicApi
    @Operation(summary = "公开话题聚合计数")
    @GetMapping("/topics")
    public Result<List<TopicVO>> topics() {
        return Result.ok(postService.topics());
    }

    @Operation(summary = "我的动态")
    @GetMapping("/mine")
    public Result<PageResult<PostVO>> mine(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(postService.mine(UserContext.require().id(), status, page, size));
    }

    @PublicApi
    @Operation(summary = "动态详情，非公开内容仅作者或管理员可见")
    @GetMapping("/{id}")
    public Result<PostVO> detail(@PathVariable @Positive Long id, HttpServletRequest request) {
        PostVO detail = postService.detail(id, UserContext.get());
        if ("PUBLISHED".equals(detail.status())) {
            visitStatsService.recordContent("POST", id, request);
        }
        return Result.ok(detail);
    }

    @Operation(summary = "发布动态，进入待审核")
    @PostMapping
    public Result<PostVO> create(@Valid @RequestBody CreatePostRequest request) {
        return Result.ok(postService.create(UserContext.require().id(), request));
    }

    @Operation(summary = "编辑动态，作者编辑后重新送审")
    @PutMapping("/{id}")
    public Result<PostVO> update(@PathVariable @Positive Long id,
                                 @Valid @RequestBody CreatePostRequest request) {
        return Result.ok(postService.update(id, UserContext.require(), request));
    }

    @Operation(summary = "删除动态，作者或管理员")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable @Positive Long id) {
        postService.delete(id, UserContext.require());
        return Result.ok();
    }
}
