package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.TagVO;
import com.chengyi.security.PublicApi;
import com.chengyi.service.ArchiveTagService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "档案标签")
@RestController
@RequestMapping("/tags")
public class TagController {

    private final ArchiveTagService tagService;

    public TagController(ArchiveTagService tagService) {
        this.tagService = tagService;
    }

    @PublicApi
    @GetMapping
    public Result<List<TagVO>> list() {
        return Result.ok(tagService.publicList());
    }
}
