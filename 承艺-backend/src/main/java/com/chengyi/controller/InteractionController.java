package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.FavoriteFolderMoveRequest;
import com.chengyi.dto.FavoriteFolderRequest;
import com.chengyi.dto.FavoriteFolderVO;
import com.chengyi.dto.FavoriteInteractionVO;
import com.chengyi.dto.FavoriteVO;
import com.chengyi.dto.InteractionStatusRequest;
import com.chengyi.dto.InteractionStatusVO;
import com.chengyi.dto.InteractionTargetRequest;
import com.chengyi.dto.LikeInteractionVO;
import com.chengyi.dto.LikeVO;
import com.chengyi.security.UserContext;
import com.chengyi.service.InteractionService;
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
import java.util.Map;

/** 点赞、收藏、自定义收藏夹与批量互动状态接口。 */
@Tag(name = "互动")
@RestController
@RequestMapping("/interactions")
public class InteractionController {

    private final InteractionService interactionService;

    public InteractionController(InteractionService interactionService) {
        this.interactionService = interactionService;
    }

    @Operation(summary = "切换点赞")
    @PostMapping("/like")
    public Result<LikeInteractionVO> toggleLike(@Valid @RequestBody InteractionTargetRequest request) {
        return Result.ok(interactionService.toggleLike(
                UserContext.require().id(), request.targetType(), request.targetId()));
    }

    @Operation(summary = "切换收藏")
    @PostMapping("/favorite")
    public Result<FavoriteInteractionVO> toggleFavorite(@Valid @RequestBody InteractionTargetRequest request) {
        return Result.ok(interactionService.toggleFavorite(
                UserContext.require().id(), request.targetType(), request.targetId()));
    }

    @Operation(summary = "批量查询点赞与收藏状态")
    @PostMapping("/status")
    public Result<Map<Long, InteractionStatusVO>> status(@Valid @RequestBody InteractionStatusRequest request) {
        return Result.ok(interactionService.status(
                UserContext.require().id(), request.targetType(), request.targetIds()));
    }

    @Operation(summary = "我的点赞列表")
    @GetMapping("/likes")
    public Result<List<LikeVO>> myLikes(@RequestParam(required = false) String targetType) {
        return Result.ok(interactionService.myLikes(UserContext.require().id(), targetType));
    }

    @Operation(summary = "我的收藏列表，可按收藏夹过滤")
    @GetMapping("/favorites")
    public Result<List<FavoriteVO>> myFavorites(@RequestParam(required = false) String targetType,
                                                @RequestParam(required = false) Long folderId) {
        return Result.ok(interactionService.myFavorites(UserContext.require().id(), targetType, folderId));
    }

    @Operation(summary = "我的收藏夹列表")
    @GetMapping("/favorite-folders")
    public Result<List<FavoriteFolderVO>> folders() {
        return Result.ok(interactionService.favoriteFolders(UserContext.require().id()));
    }

    @Operation(summary = "创建收藏夹")
    @PostMapping("/favorite-folders")
    public Result<FavoriteFolderVO> createFolder(@Valid @RequestBody FavoriteFolderRequest request) {
        return Result.ok(interactionService.createFavoriteFolder(UserContext.require().id(), request));
    }

    @Operation(summary = "重命名收藏夹")
    @PutMapping("/favorite-folders/{folderId}")
    public Result<FavoriteFolderVO> updateFolder(@PathVariable Long folderId,
                                                 @Valid @RequestBody FavoriteFolderRequest request) {
        return Result.ok(interactionService.updateFavoriteFolder(
                UserContext.require().id(), folderId, request));
    }

    @Operation(summary = "删除收藏夹，夹内收藏自动移出而不会删除")
    @DeleteMapping("/favorite-folders/{folderId}")
    public Result<Void> deleteFolder(@PathVariable Long folderId) {
        interactionService.deleteFavoriteFolder(UserContext.require().id(), folderId);
        return Result.ok();
    }

    @Operation(summary = "批量将收藏移入收藏夹；folderId 为 null 时移出收藏夹")
    @PutMapping("/favorites/folder")
    public Result<Void> moveFavorites(@Valid @RequestBody FavoriteFolderMoveRequest request) {
        interactionService.moveFavorites(UserContext.require().id(), request.favoriteIds(), request.folderId());
        return Result.ok();
    }
}
