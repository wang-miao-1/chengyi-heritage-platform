package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.dto.RegionArchiveVO;
import com.chengyi.dto.RegionStatVO;
import com.chengyi.entity.Archive;
import com.chengyi.mapper.ArchiveMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 非遗地图服务：按地区聚合已发布档案，展示非遗分布。
 */
@Service
public class HeritageMapService {

    private final ArchiveMapper archiveMapper;

    public HeritageMapService(ArchiveMapper archiveMapper) {
        this.archiveMapper = archiveMapper;
    }

    /** 各地区档案数量统计，按数量倒序 */
    public List<RegionStatVO> regions() {
        List<Archive> archives = archiveMapper.selectList(Wrappers.<Archive>lambdaQuery()
                .eq(Archive::getStatus, ArchiveService.STATUS_PUBLISHED)
                .isNotNull(Archive::getRegion)
                .ne(Archive::getRegion, "")
                .select(Archive::getId, Archive::getRegion));
        Map<String, Long> counts = new HashMap<>();
        for (Archive a : archives) {
            String region = a.getRegion().trim();
            if (!region.isEmpty()) {
                counts.merge(region, 1L, Long::sum);
            }
        }
        List<RegionStatVO> result = new ArrayList<>();
        counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .forEach(e -> result.add(new RegionStatVO(e.getKey(), e.getValue())));
        return result;
    }

    /** 某地区的非遗档案列表 */
    public List<RegionArchiveVO> regionArchives(String region) {
        if (region == null || region.isBlank()) {
            return List.of();
        }
        return archiveMapper.selectList(Wrappers.<Archive>lambdaQuery()
                        .eq(Archive::getStatus, ArchiveService.STATUS_PUBLISHED)
                        .eq(Archive::getRegion, region.trim())
                        .orderByDesc(Archive::getId))
                .stream()
                .map(a -> new RegionArchiveVO(a.getId(), a.getName(), a.getCraftType(),
                        a.getHeritageLevel(), a.getCoverUrl(), a.getIntro()))
                .toList();
    }
}
