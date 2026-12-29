package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.ratelimit.RateLimit;
import com.chengyi.security.UserContext;
import com.chengyi.service.AiRecognizeService;
import com.chengyi.service.StorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * AiRecognizeController —— AI 识艺接口
 * 默认需要登录（未标注 @PublicApi）
 */
@Tag(name = "AI 识艺")
@RestController
@RequestMapping("/ai/recognize")
public class AiRecognizeController {

    private final StorageService storageService;
    private final AiRecognizeService aiRecognizeService;

    public AiRecognizeController(StorageService storageService, AiRecognizeService aiRecognizeService) {
        this.storageService = storageService;
        this.aiRecognizeService = aiRecognizeService;
    }

    @Operation(summary = "上传图片并创建识艺异步任务，返回 taskId")
    @RateLimit("recognize")
    @PostMapping("")
    public Result<Long> recognize(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "archiveId", required = false) Long archiveId) {
        var user = UserContext.require();
        var asset = storageService.store(file, user.id());
        return Result.ok(aiRecognizeService.start(user.id(), asset, archiveId));
    }
}
