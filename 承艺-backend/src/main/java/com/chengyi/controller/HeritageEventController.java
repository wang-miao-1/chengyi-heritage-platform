package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.HeritageEventVO;
import com.chengyi.entity.HeritageEvent;
import com.chengyi.security.PublicApi;
import com.chengyi.security.RequireAdmin;
import com.chengyi.service.HeritageEventService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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

/** 非遗文化日历 */
@Tag(name = "文化日历")
@RestController
@RequestMapping("/heritage-events")
public class HeritageEventController {

    private final HeritageEventService eventService;

    public HeritageEventController(HeritageEventService eventService) {
        this.eventService = eventService;
    }

    @PublicApi
    @Operation(summary = "按月查询已发布事件")
    @GetMapping
    public Result<List<HeritageEventVO>> listByMonth(@RequestParam int year,
                                                     @RequestParam int month,
                                                     @RequestParam(required = false) String category) {
        return Result.ok(eventService.listByMonth(year, month, category));
    }

    @PublicApi
    @Operation(summary = "即将到来的事件")
    @GetMapping("/upcoming")
    public Result<List<HeritageEventVO>> upcoming(@RequestParam(defaultValue = "10") int limit) {
        return Result.ok(eventService.upcoming(limit));
    }

    @PublicApi
    @Operation(summary = "事件详情")
    @GetMapping("/{id}")
    public Result<HeritageEventVO> detail(@PathVariable Long id) {
        return Result.ok(eventService.detail(id));
    }

    @RequireAdmin
    @Operation(summary = "管理员创建事件")
    @PostMapping
    public Result<HeritageEventVO> create(@RequestBody HeritageEvent event) {
        return Result.ok(eventService.create(event));
    }

    @RequireAdmin
    @Operation(summary = "管理员更新事件")
    @PutMapping("/{id}")
    public Result<HeritageEventVO> update(@PathVariable Long id, @RequestBody HeritageEvent event) {
        return Result.ok(eventService.update(id, event));
    }

    @RequireAdmin
    @Operation(summary = "管理员删除事件")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        eventService.delete(id);
        return Result.ok();
    }
}
