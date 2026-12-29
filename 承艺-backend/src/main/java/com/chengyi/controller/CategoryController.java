package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.CategoryRequest;
import com.chengyi.dto.CategoryStatusRequest;
import com.chengyi.dto.CategoryVO;
import com.chengyi.security.PublicApi;
import com.chengyi.security.RequireAdmin;
import com.chengyi.service.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "技艺分类")
@Validated
@RestController
@RequestMapping("/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @PublicApi
    @GetMapping
    public Result<List<CategoryVO>> list() {
        return Result.ok(categoryService.publicList());
    }

    @PublicApi
    @GetMapping("/tree")
    public Result<List<CategoryVO>> tree() {
        return Result.ok(categoryService.publicTree());
    }

    @RequireAdmin
    @GetMapping("/admin/tree")
    public Result<List<CategoryVO>> adminTree() {
        return Result.ok(categoryService.adminTree());
    }

    @RequireAdmin
    @GetMapping("/admin/list")
    public Result<List<CategoryVO>> adminList() {
        return Result.ok(categoryService.adminList());
    }

    @RequireAdmin
    @Operation(summary = "创建多级分类")
    @PostMapping
    public Result<CategoryVO> create(@Valid @RequestBody CategoryRequest request) {
        return Result.ok(categoryService.create(request));
    }

    @RequireAdmin
    @Operation(summary = "编辑或移动分类")
    @PutMapping("/{id}")
    public Result<CategoryVO> update(@PathVariable @Positive Long id,
                                     @Valid @RequestBody CategoryRequest request) {
        return Result.ok(categoryService.update(id, request));
    }

    @RequireAdmin
    @Operation(summary = "启停分类；停用会级联子级并撤回公开档案")
    @PutMapping("/{id}/status")
    public Result<CategoryVO> status(@PathVariable @Positive Long id,
                                     @Valid @RequestBody CategoryStatusRequest request) {
        return Result.ok(categoryService.updateStatus(id, request.enabled()));
    }

    @RequireAdmin
    @Operation(summary = "删除无子级且无档案引用的分类")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable @Positive Long id) {
        categoryService.delete(id);
        return Result.ok();
    }
}
