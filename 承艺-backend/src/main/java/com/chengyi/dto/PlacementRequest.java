package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record PlacementRequest(
        @NotBlank(message = "请选择运营位置")
        @Pattern(regexp = "HOME_BANNER|HOME_RECOMMEND|GALLERY_RECOMMEND|COMMUNITY_RECOMMEND",
                message = "运营位置不合法")
        String position,

        @NotBlank(message = "请填写标题")
        @Size(max = 100, message = "标题最多 100 字符")
        String title,

        @Size(max = 255, message = "副标题最多 255 字符")
        String subtitle,

        @Size(max = 512, message = "图片地址过长")
        String imageUrl,

        @NotBlank(message = "请选择跳转类型")
        @Pattern(regexp = "ARCHIVE|WORK|POST|COURSE|EXTERNAL|NONE", message = "跳转类型不合法")
        String targetType,

        Long targetId,

        @Size(max = 512, message = "链接地址过长")
        String linkUrl,

        Integer sort,
        Boolean enabled,
        LocalDateTime startAt,
        LocalDateTime endAt
) {
}
