package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.PublicCourseQuizVO;
import com.chengyi.dto.QuizAttemptRequest;
import com.chengyi.dto.QuizAttemptResultVO;
import com.chengyi.dto.WrongQuestionRetryRequest;
import com.chengyi.dto.WrongQuestionRetryVO;
import com.chengyi.dto.WrongQuestionVO;
import com.chengyi.security.UserContext;
import com.chengyi.service.CourseQuizService;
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

@Tag(name = "课程测验与错题本")
@RestController
@RequestMapping("/learning")
public class LearningQuizController {
    private final CourseQuizService quizService;

    public LearningQuizController(CourseQuizService quizService) {
        this.quizService = quizService;
    }

    @Operation(summary = "当前课程的公开测验；无公开测验时data为null")
    @GetMapping("/quizzes/courses/{courseId}")
    public Result<PublicCourseQuizVO> courseQuiz(@PathVariable Long courseId) {
        UserContext.require();
        return Result.ok(quizService.publicQuizByCourse(courseId));
    }

    @Operation(summary = "公开测验题目，不包含正确答案和解析")
    @GetMapping("/quizzes/{quizId}")
    public Result<PublicCourseQuizVO> quiz(@PathVariable Long quizId) {
        UserContext.require();
        return Result.ok(quizService.publicQuiz(quizId));
    }

    @Operation(summary = "提交作答并由服务端评分")
    @PostMapping("/quizzes/{quizId}/attempts")
    public Result<QuizAttemptResultVO> submit(@PathVariable Long quizId,
                                              @Valid @RequestBody QuizAttemptRequest request) {
        return Result.ok(quizService.submitAttempt(quizId, UserContext.require().id(), request));
    }

    @Operation(summary = "当前用户在该测验下的作答记录")
    @GetMapping("/quizzes/{quizId}/attempts/mine")
    public Result<List<QuizAttemptResultVO>> myAttempts(@PathVariable Long quizId) {
        return Result.ok(quizService.myAttempts(quizId, UserContext.require().id()));
    }

    @Operation(summary = "当前用户错题本，可按课程筛选")
    @GetMapping("/wrong-questions")
    public Result<List<WrongQuestionVO>> wrongQuestions(@RequestParam(required = false) Long courseId) {
        return Result.ok(quizService.myWrongQuestions(UserContext.require().id(), courseId));
    }

    @Operation(summary = "重试未掌握错题并由服务端判分")
    @PostMapping("/wrong-questions/{wrongId}/retry")
    public Result<WrongQuestionRetryVO> retry(@PathVariable Long wrongId,
                                              @Valid @RequestBody WrongQuestionRetryRequest request) {
        return Result.ok(quizService.retryWrongQuestion(wrongId, UserContext.require().id(), request));
    }
}
