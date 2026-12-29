package com.chengyi.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateArchiveRequest(
        @NotBlank(message = "请填写档案名称")
        @Size(max = 100, message = "档案名称最多 100 字符")
        String name,

        @NotBlank(message = "请填写技艺类型")
        @Size(max = 50, message = "技艺类型最多 50 字符")
        String craftType,

        @NotNull(message = "请选择分类")
        Long categoryId,

        @NotBlank(message = "请填写档案简介")
        @Size(max = 5000, message = "档案简介最多 5000 字符")
        String intro,

        @Size(max = 50000, message = "富文本正文最多 50000 字符")
        String richContent,

        @Size(max = 30000, message = "历史脉络最多 30000 字符")
        String history,

        @Size(max = 10000, message = "工具材料说明最多 10000 字符")
        String toolsMaterial,

        @Size(max = 100, message = "地区最多 100 字符")
        String region,

        @Size(max = 50, message = "非遗级别最多 50 字符")
        String heritageLevel,

        @Size(max = 512, message = "封面地址过长")
        String coverUrl,

        @Size(max = 512, message = "封面视频地址过长")
        String coverVideoUrl,

        @Size(max = 30, message = "图集最多 30 张")
        List<@Size(max = 512, message = "图片地址过长") String> galleryUrls,

        @Size(max = 20, message = "视频切片最多 20 个")
        List<@Valid ArchiveVideoClipRequest> videoClips,

        @Size(max = 20, message = "标签最多 20 个")
        List<@NotBlank(message = "标签不能为空") @Size(max = 30, message = "单个标签最多 30 字符") String> tags,

        Long masterId,

        @NotEmpty(message = "至少填写一道工序")
        @Size(max = 100, message = "工序最多 100 个")
        List<@Valid ArchiveStepRequest> steps
) {
}
