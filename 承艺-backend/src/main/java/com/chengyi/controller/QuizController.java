package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.HeritageQuizQuestionVO;
import com.chengyi.dto.QuizResultVO;
import com.chengyi.dto.QuizStatsVO;
import com.chengyi.dto.QuizSubmitRequest;
import com.chengyi.security.PublicApi;
import com.chengyi.security.UserContext;
import com.chengyi.service.QuizService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 非遗答题闯关 */
@Tag(name = "答题闯关")
@RestController
@RequestMapping("/quizzes")
public class QuizController {

    private final QuizService quizService;

    public QuizController(QuizService quizService) {
        this.quizService = quizService;
    }

    @PublicApi
    @Operation(summary = "随机抽题")
    @GetMapping("/random")
    public Result<List<HeritageQuizQuestionVO>> random(@RequestParam(defaultValue = "5") int limit,
                                               @RequestParam(required = false) String category,
                                               @RequestParam(required = false) String difficulty) {
        return Result.ok(quizService.randomQuestions(limit, category, difficulty));
    }

    @Operation(summary = "提交答案")
    @PostMapping("/submit")
    public Result<QuizResultVO> submit(@Valid @RequestBody QuizSubmitRequest request) {
        return Result.ok(quizService.submit(UserContext.require().id(), request));
    }

    @Operation(summary = "我的答题统计")
    @GetMapping("/stats")
    public Result<QuizStatsVO> stats() {
        return Result.ok(quizService.stats(UserContext.require().id()));
    }
}
