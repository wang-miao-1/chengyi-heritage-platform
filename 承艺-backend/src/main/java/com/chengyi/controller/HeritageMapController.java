package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.RegionArchiveVO;
import com.chengyi.dto.RegionStatVO;
import com.chengyi.security.PublicApi;
import com.chengyi.service.HeritageMapService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 非遗地图 */
@Tag(name = "非遗地图")
@RestController
@RequestMapping("/heritage-map")
public class HeritageMapController {

    private final HeritageMapService mapService;

    public HeritageMapController(HeritageMapService mapService) {
        this.mapService = mapService;
    }

    @PublicApi
    @Operation(summary = "各地区非遗统计")
    @GetMapping("/regions")
    public Result<List<RegionStatVO>> regions() {
        return Result.ok(mapService.regions());
    }

    @PublicApi
    @Operation(summary = "某地区的非遗档案")
    @GetMapping("/region")
    public Result<List<RegionArchiveVO>> regionArchives(@RequestParam String region) {
        return Result.ok(mapService.regionArchives(region));
    }
}
