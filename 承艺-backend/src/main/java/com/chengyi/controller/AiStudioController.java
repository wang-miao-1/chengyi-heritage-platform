package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.AiGenerateRequest;
import com.chengyi.dto.AiTtsRequest;
import com.chengyi.dto.AiUsageQuotaVO;
import com.chengyi.mapper.AiTaskMapper;
import com.chengyi.ratelimit.RateLimit;
import com.chengyi.security.UserContext;
import com.chengyi.service.AiQuotaConfigService;
import com.chengyi.service.AiStudioService;
import com.chengyi.service.StorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;

@Tag(name = "AI 工坊")
@RestController
@RequestMapping("/ai")
public class AiStudioController {

    private final StorageService storageService;
    private final AiStudioService studioService;
    private final AiQuotaConfigService quotaConfigService;
    private final AiTaskMapper taskMapper;

    public AiStudioController(StorageService storageService, AiStudioService studioService,
                              AiQuotaConfigService quotaConfigService, AiTaskMapper taskMapper) {
        this.storageService = storageService;
        this.studioService = studioService;
        this.quotaConfigService = quotaConfigService;
        this.taskMapper = taskMapper;
    }

    @Operation(summary = "当前用户今日 AI 配额与剩余次数")
    @GetMapping("/quota")
    public Result<AiUsageQuotaVO> quota() {
        Long userId = UserContext.require().id();
        int dailyQuota = quotaConfigService.getEffectiveDailyQuota();
        int used = taskMapper.todayUsage(userId, LocalDate.now());
        return Result.ok(new AiUsageQuotaVO(dailyQuota, used, Math.max(0, dailyQuota - used)));
    }

    @Operation(summary = "上传动作视频并创建拆招任务")
    @RateLimit("breakdown")
    @PostMapping("/analyze-video")
    public Result<Long> analyzeVideo(@RequestParam("file") MultipartFile file,
                                     @RequestParam(required = false) Long archiveId) {
        Long userId = UserContext.require().id();
        var video = storageService.storeVideo(file, userId);
        return Result.ok(studioService.startBreakdown(userId, video, archiveId));
    }

    @Operation(summary = "创建 AI 生纹任务，参考图使用已上传 fileId")
    @RateLimit("generate")
    @PostMapping("/generate")
    public Result<Long> generate(@Valid @RequestBody AiGenerateRequest request) {
        return Result.ok(studioService.startGenerate(UserContext.require().id(), request));
    }

    @Operation(summary = "创建真实 TTS 音频任务")
    @RateLimit("tts")
    @PostMapping("/tts")
    public Result<Long> tts(@Valid @RequestBody AiTtsRequest request) {
        return Result.ok(studioService.startTts(UserContext.require().id(), request));
    }
}
