package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.MasterReviewWorkVO;
import com.chengyi.dto.MasterWorkReviewRequest;
import com.chengyi.dto.MasterWorkReviewVO;
import com.chengyi.security.PublicApi;
import com.chengyi.security.UserContext;
import com.chengyi.service.MasterWorkReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "传承人作品复核")
@Validated
@RestController
public class MasterWorkReviewController {
    private final MasterWorkReviewService reviewService;

    public MasterWorkReviewController(MasterWorkReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @Operation(summary = "提交或更新当前传承人对作品的复核")
    @PutMapping("/masters/workbench/works/{workId}/review")
    public Result<MasterWorkReviewVO> upsert(@PathVariable @Positive Long workId,
                                             @Valid @RequestBody MasterWorkReviewRequest request) {
        return Result.ok(reviewService.upsert(UserContext.require(), workId, request));
    }

    @Operation(summary = "当前传承人待复核作品，已公开且必要信息完整")
    @GetMapping("/masters/workbench/review-works")
    public Result<List<MasterReviewWorkVO>> pendingWorks() {
        return Result.ok(reviewService.pendingWorks(UserContext.require()));
    }

    @Operation(summary = "当前传承人的复核记录")
    @GetMapping("/masters/workbench/reviews/mine")
    public Result<List<MasterWorkReviewVO>> mine() {
        return Result.ok(reviewService.mine(UserContext.require()));
    }

    @PublicApi
    @Operation(summary = "已公开作品的传承人复核")
    @GetMapping("/works/{workId}/master-reviews")
    public Result<List<MasterWorkReviewVO>> publicReviews(@PathVariable @Positive Long workId) {
        return Result.ok(reviewService.publicReviews(workId));
    }
}
