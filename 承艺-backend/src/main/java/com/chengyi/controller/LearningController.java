package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.CertificateVerificationVO;
import com.chengyi.dto.CheckInRequest;
import com.chengyi.dto.CourseCertificateVO;
import com.chengyi.dto.LearningCheckInStatsVO;
import com.chengyi.dto.LearningCheckInVO;
import com.chengyi.dto.LearningDashboardVO;
import com.chengyi.dto.LearningNoteVO;
import com.chengyi.dto.NoteRequest;
import com.chengyi.dto.PracticeRequest;
import com.chengyi.dto.PracticeSubmissionVO;
import com.chengyi.security.PublicApi;
import com.chengyi.security.UserContext;
import com.chengyi.service.CourseCertificateService;
import com.chengyi.service.CourseService;
import com.chengyi.service.LearningCheckInService;
import com.chengyi.service.LearningResourceService;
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

import java.util.List;

@Tag(name = "学习记录")
@RestController
@RequestMapping("/learning")
public class LearningController {
    private final LearningResourceService learningService;
    private final CourseService courseService;
    private final LearningCheckInService checkInService;
    private final CourseCertificateService certificateService;

    public LearningController(LearningResourceService learningService, CourseService courseService,
                              LearningCheckInService checkInService, CourseCertificateService certificateService) {
        this.learningService = learningService;
        this.courseService = courseService;
        this.checkInService = checkInService;
        this.certificateService = certificateService;
    }

    @GetMapping("/dashboard")
    @Operation(summary = "当前用户学习看板")
    public Result<LearningDashboardVO> dashboard() {
        return Result.ok(courseService.dashboard(UserContext.require().id()));
    }

    @GetMapping("/notes")
    public Result<List<LearningNoteVO>> notes(@RequestParam Long courseId, @RequestParam Long chapterId) {
        return Result.ok(learningService.notes(UserContext.require().id(), courseId, chapterId));
    }

    @PostMapping("/notes")
    public Result<LearningNoteVO> createNote(@Valid @RequestBody NoteRequest request) {
        return Result.ok(learningService.createNote(UserContext.require().id(), request));
    }

    @PutMapping("/notes/{id}")
    public Result<LearningNoteVO> updateNote(@PathVariable Long id, @Valid @RequestBody NoteRequest request) {
        return Result.ok(learningService.updateNote(UserContext.require().id(), id, request));
    }

    @DeleteMapping("/notes/{id}")
    public Result<Void> deleteNote(@PathVariable Long id) {
        learningService.deleteNote(UserContext.require().id(), id);
        return Result.ok();
    }

    @GetMapping("/practices")
    public Result<List<PracticeSubmissionVO>> practices(@RequestParam Long courseId, @RequestParam Long chapterId) {
        return Result.ok(learningService.practices(UserContext.require().id(), courseId, chapterId));
    }

    @PostMapping("/practices")
    @Operation(summary = "保存章节练习，图片通过 /files 上传")
    public Result<PracticeSubmissionVO> submitPractice(@Valid @RequestBody PracticeRequest request) {
        return Result.ok(learningService.submitPractice(UserContext.require().id(), request));
    }

    @PostMapping("/check-ins")
    @Operation(summary = "今日学习打卡；同用户同课程同日更新原记录")
    public Result<LearningCheckInVO> checkIn(@Valid @RequestBody CheckInRequest request) {
        return Result.ok(checkInService.checkIn(UserContext.require().id(), request));
    }

    @GetMapping("/check-ins")
    @Operation(summary = "当前用户打卡历史，可按课程和章节筛选")
    public Result<List<LearningCheckInVO>> checkInHistory(@RequestParam(required = false) Long courseId,
                                                          @RequestParam(required = false) Long chapterId) {
        return Result.ok(checkInService.history(UserContext.require().id(), courseId, chapterId));
    }

    @GetMapping("/check-ins/stats")
    @Operation(summary = "当前用户打卡次数、连续天数和总学习时长")
    public Result<LearningCheckInStatsVO> checkInStats(@RequestParam(required = false) Long courseId) {
        return Result.ok(checkInService.stats(UserContext.require().id(), courseId));
    }

    @PostMapping("/certificates/{courseId}")
    @Operation(summary = "全部已发布章节完成后生成结业证书，重复请求返回原证书")
    public Result<CourseCertificateVO> issueCertificate(@PathVariable Long courseId) {
        return Result.ok(certificateService.issue(UserContext.require().id(), courseId));
    }

    @GetMapping("/certificates")
    @Operation(summary = "当前用户结业证书列表")
    public Result<List<CourseCertificateVO>> myCertificates() {
        return Result.ok(certificateService.myCertificates(UserContext.require().id()));
    }

    @PublicApi
    @GetMapping("/certificates/verify/{certificateNo}")
    @Operation(summary = "公开验证结业证书，不返回用户隐私")
    public Result<CertificateVerificationVO> verifyCertificate(@PathVariable String certificateNo) {
        return Result.ok(certificateService.verify(certificateNo));
    }
}
