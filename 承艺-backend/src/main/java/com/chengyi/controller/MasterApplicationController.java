package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.ApplyMasterRequest;
import com.chengyi.dto.ReviewApplicationRequest;
import com.chengyi.entity.MasterApplication;
import com.chengyi.security.RequireAdmin;
import com.chengyi.security.UserContext;
import com.chengyi.service.MasterApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * MasterApplicationController —— 传承人申请接口
 */
@Tag(name = "传承人申请")
@RestController
@RequestMapping("/master-applications")
public class MasterApplicationController {

    private final MasterApplicationService masterApplicationService;

    public MasterApplicationController(MasterApplicationService masterApplicationService) {
        this.masterApplicationService = masterApplicationService;
    }

    @Operation(summary = "提交传承人申请")
    @PostMapping
    public Result<MasterApplication> apply(@Valid @RequestBody ApplyMasterRequest request) {
        return Result.ok(masterApplicationService.apply(
                UserContext.require().id(),
                request.realName(), request.craftType(), request.bio(),
                request.workIds(), request.imageFileIds()));
    }

    @Operation(summary = "我的申请历史")
    @GetMapping("/mine")
    public Result<List<MasterApplication>> mine() {
        return Result.ok(masterApplicationService.myApplications(UserContext.require().id()));
    }

    @RequireAdmin
    @Operation(summary = "所有待审核申请（管理员）")
    @GetMapping
    public Result<List<MasterApplication>> pending() {
        return Result.ok(masterApplicationService.pending());
    }

    @RequireAdmin
    @Operation(summary = "审核传承人申请")
    @PutMapping("/{id}/review")
    public Result<MasterApplication> review(@PathVariable Long id,
                                              @Valid @RequestBody ReviewApplicationRequest request) {
        return Result.ok(masterApplicationService.review(
                id, UserContext.require().id(),
                request.approved(), request.remark()));
    }
}
