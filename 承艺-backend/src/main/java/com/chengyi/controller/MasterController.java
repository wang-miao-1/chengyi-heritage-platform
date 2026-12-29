package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.AssignPracticeRequest;
import com.chengyi.dto.AuditRequest;
import com.chengyi.dto.BookingSlotRequest;
import com.chengyi.dto.BookingSlotVO;
import com.chengyi.dto.CourseVO;
import com.chengyi.dto.MasterCardVO;
import com.chengyi.dto.MasterProfileVO;
import com.chengyi.dto.PracticeVO;
import com.chengyi.dto.ReviewPracticeRequest;
import com.chengyi.dto.SubmitPracticeRequest;
import com.chengyi.security.PublicApi;
import com.chengyi.security.RequireAdmin;
import com.chengyi.security.UserContext;
import com.chengyi.service.BookingService;
import com.chengyi.service.MasterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "传承人工作室")
@RestController
@RequestMapping("/masters")
public class MasterController {
    private final MasterService masterService;
    private final BookingService bookingService;

    public MasterController(MasterService masterService, BookingService bookingService) {
        this.masterService = masterService;
        this.bookingService = bookingService;
    }

    @PublicApi
    @Operation(summary = "审核通过的传承人列表")
    @GetMapping
    public Result<List<MasterCardVO>> masters() {
        return Result.ok(masterService.listApprovedMasters());
    }

    @PublicApi
    @Operation(summary = "传承人公开主页")
    @GetMapping("/{masterUserId}")
    public Result<MasterProfileVO> profile(@PathVariable Long masterUserId) {
        return Result.ok(masterService.profile(masterUserId));
    }

    @PublicApi
    @Operation(summary = "传承人当前可约时段")
    @GetMapping("/{masterUserId}/slots")
    public Result<List<BookingSlotVO>> availableSlots(@PathVariable Long masterUserId) {
        return Result.ok(bookingService.availableSlots(masterUserId));
    }

    @Operation(summary = "工作台课程列表")
    @GetMapping("/workbench/courses")
    public Result<List<CourseVO>> workbenchCourses() {
        return Result.ok(masterService.workbenchCourses(UserContext.require()));
    }

    @Operation(summary = "学员提交练习人工点评")
    @PostMapping("/practices")
    public Result<PracticeVO> submitPractice(@Valid @RequestBody SubmitPracticeRequest request) {
        return Result.ok(masterService.submitPractice(UserContext.require().id(), request));
    }

    @Operation(summary = "分配给当前传承人的练习")
    @GetMapping("/workbench/practices")
    public Result<List<PracticeVO>> workbenchPractices() {
        return Result.ok(masterService.workbenchPractices(UserContext.require()));
    }

    @Operation(summary = "按练习归属读取图片")
    @GetMapping("/practices/{practiceId}/image")
    public ResponseEntity<byte[]> practiceImage(@PathVariable Long practiceId) {
        MasterService.PracticeImage image = masterService.practiceImage(practiceId, UserContext.require());
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(image.mime())).body(image.bytes());
    }

    @Operation(summary = "传承人工点评练习")
    @PutMapping("/workbench/practices/{practiceId}/review")
    public Result<PracticeVO> reviewPractice(@PathVariable Long practiceId,
                                              @Valid @RequestBody ReviewPracticeRequest request) {
        return Result.ok(masterService.reviewPractice(practiceId, UserContext.require(), request));
    }

    @RequireAdmin
    @Operation(summary = "全部练习记录（管理员）")
    @GetMapping("/admin/practices")
    public Result<List<PracticeVO>> allPractices() {
        return Result.ok(masterService.allPractices());
    }

    @RequireAdmin
    @Operation(summary = "分配练习传承人（管理员）")
    @PutMapping("/admin/practices/{practiceId}/assignment")
    public Result<PracticeVO> assignPractice(@PathVariable Long practiceId,
                                              @Valid @RequestBody AssignPracticeRequest request) {
        return Result.ok(masterService.assignPractice(practiceId, request.masterUserId()));
    }

    @RequireAdmin
    @Operation(summary = "审核练习作品（管理员）")
    @PutMapping("/admin/practices/{practiceId}/audit")
    public Result<PracticeVO> auditPractice(@PathVariable Long practiceId,
                                             @Valid @RequestBody AuditRequest request) {
        return Result.ok(masterService.auditPractice(practiceId, UserContext.require().id(), request));
    }

    @Operation(summary = "我的可约时段")
    @GetMapping("/workbench/slots")
    public Result<List<BookingSlotVO>> mySlots() {
        return Result.ok(bookingService.mySlots(UserContext.require()));
    }

    @Operation(summary = "新建可约时段")
    @PostMapping("/workbench/slots")
    public Result<BookingSlotVO> createSlot(@Valid @RequestBody BookingSlotRequest request) {
        return Result.ok(bookingService.createSlot(UserContext.require(), request));
    }

    @Operation(summary = "修改可约时段")
    @PutMapping("/workbench/slots/{slotId}")
    public Result<BookingSlotVO> updateSlot(@PathVariable Long slotId,
                                             @Valid @RequestBody BookingSlotRequest request) {
        return Result.ok(bookingService.updateSlot(slotId, UserContext.require(), request));
    }

    @Operation(summary = "删除无预约记录的时段")
    @DeleteMapping("/workbench/slots/{slotId}")
    public Result<Void> deleteSlot(@PathVariable Long slotId) {
        bookingService.deleteSlot(slotId, UserContext.require());
        return Result.ok();
    }
}
