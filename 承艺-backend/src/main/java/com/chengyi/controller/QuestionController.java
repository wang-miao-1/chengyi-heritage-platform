package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.AnswerVO;
import com.chengyi.dto.CreateAnswerRequest;
import com.chengyi.dto.CreateQuestionRequest;
import com.chengyi.dto.QuestionVO;
import com.chengyi.security.UserContext;
import com.chengyi.service.QuestionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 问答社区 */
@Tag(name = "问答社区")
@RestController
@RequestMapping("/questions")
public class QuestionController {

    private final QuestionService questionService;

    public QuestionController(QuestionService questionService) {
        this.questionService = questionService;
    }

    @Operation(summary = "公开问题列表")
    @GetMapping
    public Result<List<QuestionVO>> list(@RequestParam(required = false) String category,
                                         @RequestParam(required = false) String status,
                                         @RequestParam(required = false) String keyword) {
        return Result.ok(questionService.list(category, status, keyword));
    }

    @Operation(summary = "问题详情（浏览数 +1）")
    @GetMapping("/{id}")
    public Result<QuestionVO> detail(@PathVariable Long id) {
        return Result.ok(questionService.detail(id));
    }

    @Operation(summary = "问题的回答列表")
    @GetMapping("/{id}/answers")
    public Result<List<AnswerVO>> answers(@PathVariable Long id) {
        return Result.ok(questionService.answers(id));
    }

    @Operation(summary = "提出问题")
    @PostMapping
    public Result<QuestionVO> create(@Valid @RequestBody CreateQuestionRequest request) {
        return Result.ok(questionService.create(UserContext.require().id(), request));
    }

    @Operation(summary = "回答问题")
    @PostMapping("/{id}/answers")
    public Result<AnswerVO> answer(@PathVariable Long id, @Valid @RequestBody CreateAnswerRequest request) {
        return Result.ok(questionService.answer(UserContext.require().id(), id, request));
    }

    @Operation(summary = "采纳回答（仅提问者）")
    @PostMapping("/answers/{answerId}/accept")
    public Result<AnswerVO> accept(@PathVariable Long answerId) {
        return Result.ok(questionService.accept(UserContext.require().id(), answerId));
    }

    @Operation(summary = "我提出的问题")
    @GetMapping("/mine")
    public Result<List<QuestionVO>> myQuestions() {
        return Result.ok(questionService.myQuestions(UserContext.require().id()));
    }
}
