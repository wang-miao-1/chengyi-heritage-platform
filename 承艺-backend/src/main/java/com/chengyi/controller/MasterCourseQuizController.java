package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.CourseQuizStatsVO;
import com.chengyi.dto.CourseQuizUpsertRequest;
import com.chengyi.dto.CourseQuizVO;
import com.chengyi.security.UserContext;
import com.chengyi.service.CourseQuizService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "课程测验管理")
@RestController
@RequestMapping("/masters/course-quizzes/courses")
public class MasterCourseQuizController {
    private final CourseQuizService quizService;

    public MasterCourseQuizController(CourseQuizService quizService) {
        this.quizService = quizService;
    }

    @Operation(summary = "课程测验及完整题目；未配置时data为null")
    @GetMapping("/{courseId}")
    public Result<CourseQuizVO> quiz(@PathVariable Long courseId) {
        return Result.ok(quizService.managedQuiz(courseId, UserContext.require()));
    }

    @Operation(summary = "全量创建或更新课程测验")
    @PutMapping("/{courseId}")
    public Result<CourseQuizVO> upsert(@PathVariable Long courseId,
                                       @Valid @RequestBody CourseQuizUpsertRequest request) {
        return Result.ok(quizService.upsertManagedQuiz(courseId, request, UserContext.require()));
    }

    @Operation(summary = "删除无作答且无错题记录的课程测验")
    @DeleteMapping("/{courseId}")
    public Result<Void> delete(@PathVariable Long courseId) {
        quizService.deleteManagedQuiz(courseId, UserContext.require());
        return Result.ok();
    }

    @Operation(summary = "课程测验与逐题作答统计")
    @GetMapping("/{courseId}/stats")
    public Result<CourseQuizStatsVO> stats(@PathVariable Long courseId) {
        return Result.ok(quizService.managedStats(courseId, UserContext.require()));
    }
}
