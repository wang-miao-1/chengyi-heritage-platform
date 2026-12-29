package com.chengyi.controller;

import com.chengyi.common.BizException;
import com.chengyi.common.Result;
import com.chengyi.entity.FileAsset;
import com.chengyi.security.CurrentUser;
import com.chengyi.security.PublicApi;
import com.chengyi.security.UserContext;
import com.chengyi.service.ImageThumbnailService;
import com.chengyi.service.StorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.concurrent.TimeUnit;

/**
 * FileController —— 图片上传与读取
 * 读取接口公开，但私有文件只允许归属者与管理员访问
 */
@Tag(name = "文件")
@RestController
@RequestMapping("/files")
public class FileController {

    private final StorageService storageService;
    private final ImageThumbnailService thumbnailService;

    public FileController(StorageService storageService, ImageThumbnailService thumbnailService) {
        this.storageService = storageService;
        this.thumbnailService = thumbnailService;
    }

    @Operation(summary = "上传图片")
    @PostMapping
    public Result<FileVO> upload(@RequestParam("file") MultipartFile file) {
        Long userId = UserContext.require().id();
        FileAsset asset = storageService.store(file, userId);
        return Result.ok(new FileVO(asset.getId(), asset.getUrl(), asset.getMime(), asset.getSize()));
    }

    @PublicApi
    @Operation(summary = "读取图片（可选 w 参数返回等比缩略图）")
    @GetMapping("/{id}")
    public ResponseEntity<byte[]> read(@PathVariable Long id,
                                       @RequestParam(value = "w", required = false) Integer w) {
        FileAsset asset = storageService.get(id);
        boolean anonymous = storageService.canReadAnonymously(asset);
        if (!anonymous) {
            CurrentUser user = UserContext.get();
            if (user == null) {
                throw new BizException(401, "请先登录");
            }
            if (!user.id().equals(asset.getOwnerId()) && !"ADMIN".equals(user.role())) {
                throw new BizException(403, "无权访问该图片");
            }
        }
        // 公开文件使用 UUID 命名且内容不可变，可长缓存；私有文件禁止任何缓存，避免权限变更后被复用。
        CacheControl cacheControl = anonymous
                ? CacheControl.maxAge(30, TimeUnit.DAYS).cachePublic().immutable()
                : CacheControl.noStore();
        byte[] body = w == null ? storageService.read(asset) : thumbnailService.thumbnail(asset, w);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(asset.getMime()))
                .cacheControl(cacheControl)
                .body(body);
    }

    /** 上传结果 */
    public record FileVO(Long id, String url, String mime, Long size) {
    }
}
