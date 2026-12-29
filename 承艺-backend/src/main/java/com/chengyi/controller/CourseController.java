package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.ChapterRequest;
import com.chengyi.dto.CourseDetailVO;
import com.chengyi.dto.CourseVO;
import com.chengyi.dto.CreateCourseRequest;
import com.chengyi.dto.LearningProgressVO;
import com.chengyi.dto.PageResult;
import com.chengyi.dto.ProgressRequest;
import com.chengyi.security.CurrentUser;
import com.chengyi.security.PublicApi;
import com.chengyi.security.UserContext;
import com.chengyi.service.CourseService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "课程")
@RestController
@RequestMapping("/courses")
public class CourseController {

    private final CourseService courseService;

    public CourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    @PublicApi
    @Operation(summary = "公开课程列表，仅返回已发布课程")
    @GetMapping
    public Result<PageResult<CourseVO>> page(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) String craftType,
            @RequestParam(required = false) String difficulty) {
        return Result.ok(courseService.page(page, size, craftType, difficulty));
    }

    @PublicApi
    @Operation(summary = "已发布课程按工艺与难度的实际数量")
    @GetMapping("/facets")
    public Result<java.util.Map<String, java.util.Map<String, Long>>> facets() {
        return Result.ok(courseService.facets());
    }

    @Operation(summary = "课程管理列表（MASTER 仅自己的课程）")
    @GetMapping("/manage")
    public Result<PageResult<CourseVO>> managePage(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(required = false) String craftType,
            @RequestParam(required = false) String difficulty) {
        return Result.ok(courseService.managePage(page, size, craftType, difficulty, UserContext.require()));
    }

    @PublicApi
    @Operation(summary = "课程详情，含讲师、章节视频与正文")
    @GetMapping("/{id}")
    public Result<CourseDetailVO> detail(@PathVariable Long id) {
        return Result.ok(courseService.detail(id, UserContext.get()));
    }

    @Operation(summary = "创建课程（MASTER/ADMIN）")
    @PostMapping
    public Result<CourseVO> create(@Valid @RequestBody CreateCourseRequest request) {
        return Result.ok(courseService.create(request, UserContext.require()));
    }

    @Operation(summary = "修改课程（教师仅自己的课程）")
    @PutMapping("/{id}")
    public Result<CourseVO> update(@PathVariable Long id, @Valid @RequestBody CreateCourseRequest request) {
        return Result.ok(courseService.update(id, request, UserContext.require()));
    }

    @Operation(summary = "发布课程（教师仅自己的课程）")
    @PostMapping("/{id}/publish")
    public Result<CourseVO> publish(@PathVariable Long id) {
        return Result.ok(courseService.publish(id, UserContext.require()));
    }

    @Operation(summary = "删除课程（教师仅自己的课程）")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        courseService.delete(id, UserContext.require());
        return Result.ok();
    }

    @Operation(summary = "添加并发布课程章节（MASTER/ADMIN）")
    @PostMapping("/{id}/chapters")
    public Result<CourseVO> publishChapter(@PathVariable Long id, @Valid @RequestBody ChapterRequest request) {
        return Result.ok(courseService.publishChapter(id, request, UserContext.require()));
    }

    @Operation(summary = "修改课程章节（MASTER/ADMIN）")
    @PutMapping("/{id}/chapters/{chapterId}")
    public Result<CourseVO> updateChapter(@PathVariable Long id, @PathVariable Long chapterId,
                                          @Valid @RequestBody ChapterRequest request) {
        return Result.ok(courseService.updateChapter(id, chapterId, request, UserContext.require()));
    }

    @Operation(summary = "删除课程章节（MASTER/ADMIN）")
    @DeleteMapping("/{id}/chapters/{chapterId}")
    public Result<Void> deleteChapter(@PathVariable Long id, @PathVariable Long chapterId) {
        courseService.deleteChapter(id, chapterId, UserContext.require());
        return Result.ok();
    }

    @Operation(summary = "保存章节学习位置和当前章节")
    @PostMapping("/{id}/progress")
    public Result<LearningProgressVO> markProgress(@PathVariable Long id,
                                                   @Valid @RequestBody ProgressRequest request) {
        CurrentUser user = UserContext.require();
        return Result.ok(courseService.markProgress(user.id(), id, request.chapterId(), request.position()));
    }

    @Operation(summary = "标记章节已完成")
    @PostMapping("/{id}/chapters/{chapterId}/complete")
    public Result<LearningProgressVO> markComplete(@PathVariable Long id, @PathVariable Long chapterId) {
        CurrentUser user = UserContext.require();
        return Result.ok(courseService.markComplete(user.id(), id, chapterId));
    }
}
