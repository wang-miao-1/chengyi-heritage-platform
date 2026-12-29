package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.dto.OperationConfigRequest;
import com.chengyi.dto.OperationConfigVO;
import com.chengyi.dto.OperationsStatsVO;
import com.chengyi.dto.PlacementRequest;
import com.chengyi.entity.AiTask;
import com.chengyi.entity.Archive;
import com.chengyi.entity.Course;
import com.chengyi.entity.OperationConfig;
import com.chengyi.entity.OperationPlacement;
import com.chengyi.entity.Post;
import com.chengyi.entity.Work;
import com.chengyi.mapper.AiTaskMapper;
import com.chengyi.mapper.ArchiveMapper;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.OperationConfigMapper;
import com.chengyi.mapper.OperationPlacementMapper;
import com.chengyi.mapper.PostMapper;
import com.chengyi.mapper.SiteVisitMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.mapper.WorkMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
public class AdminOperationsService {

    private static final Set<String> POSITIONS = Set.of("HOME_BANNER", "HOME_RECOMMEND",
            "GALLERY_RECOMMEND", "COMMUNITY_RECOMMEND");
    private static final Set<String> TARGETS_WITH_ID = Set.of("ARCHIVE", "WORK", "POST", "COURSE");

    private final OperationPlacementMapper placementMapper;
    private final OperationConfigMapper configMapper;
    private final SiteVisitMapper visitMapper;
    private final UserMapper userMapper;
    private final ArchiveMapper archiveMapper;
    private final WorkMapper workMapper;
    private final PostMapper postMapper;
    private final CourseMapper courseMapper;
    private final AiTaskMapper aiTaskMapper;

    public AdminOperationsService(OperationPlacementMapper placementMapper,
                                  OperationConfigMapper configMapper, SiteVisitMapper visitMapper,
                                  UserMapper userMapper, ArchiveMapper archiveMapper,
                                  WorkMapper workMapper, PostMapper postMapper,
                                  CourseMapper courseMapper, AiTaskMapper aiTaskMapper) {
        this.placementMapper = placementMapper;
        this.configMapper = configMapper;
        this.visitMapper = visitMapper;
        this.userMapper = userMapper;
        this.archiveMapper = archiveMapper;
        this.workMapper = workMapper;
        this.postMapper = postMapper;
        this.courseMapper = courseMapper;
        this.aiTaskMapper = aiTaskMapper;
    }

    public List<OperationPlacement> publicPlacements(String position) {
        validatePosition(position);
        LocalDateTime now = LocalDateTime.now();
        return placementMapper.selectList(Wrappers.<OperationPlacement>lambdaQuery()
                        .eq(OperationPlacement::getPosition, position)
                        .eq(OperationPlacement::getEnabled, 1)
                        .and(w -> w.isNull(OperationPlacement::getStartAt)
                                .or().le(OperationPlacement::getStartAt, now))
                        .and(w -> w.isNull(OperationPlacement::getEndAt)
                                .or().gt(OperationPlacement::getEndAt, now))
                        .orderByAsc(OperationPlacement::getSort).orderByDesc(OperationPlacement::getId))
                .stream().filter(this::isPublicTarget).toList();
    }

    public List<OperationPlacement> adminPlacements(String position) {
        if (position != null && !position.isBlank()) validatePosition(position);
        return placementMapper.selectList(Wrappers.<OperationPlacement>lambdaQuery()
                .eq(position != null && !position.isBlank(), OperationPlacement::getPosition,
                        position == null ? null : position.trim())
                .orderByAsc(OperationPlacement::getPosition)
                .orderByAsc(OperationPlacement::getSort).orderByDesc(OperationPlacement::getId));
    }

    @Transactional
    public OperationPlacement createPlacement(PlacementRequest request) {
        OperationPlacement placement = new OperationPlacement();
        applyPlacement(placement, request);
        placementMapper.insert(placement);
        return placement;
    }

    @Transactional
    public OperationPlacement updatePlacement(Long id, PlacementRequest request) {
        OperationPlacement placement = requiredPlacement(id);
        applyPlacement(placement, request);
        placementMapper.updateById(placement);
        return placement;
    }

    @Transactional
    public void deletePlacement(Long id) {
        requiredPlacement(id);
        placementMapper.deleteById(id);
    }

    public List<OperationConfigVO> publicConfigs() {
        return configMapper.selectList(Wrappers.<OperationConfig>lambdaQuery()
                        .eq(OperationConfig::getIsPublic, 1).orderByAsc(OperationConfig::getConfigKey))
                .stream().map(c -> new OperationConfigVO(c.getConfigKey(), c.getConfigValue())).toList();
    }

    public List<OperationConfig> adminConfigs() {
        return configMapper.selectList(Wrappers.<OperationConfig>lambdaQuery()
                .orderByAsc(OperationConfig::getConfigKey));
    }

    @Transactional
    public OperationConfig createConfig(OperationConfigRequest request) {
        ensureKeyAvailable(request.key(), null);
        OperationConfig config = new OperationConfig();
        applyConfig(config, request);
        configMapper.insert(config);
        return config;
    }

    @Transactional
    public OperationConfig updateConfig(Long id, OperationConfigRequest request) {
        OperationConfig config = requiredConfig(id);
        ensureKeyAvailable(request.key(), id);
        applyConfig(config, request);
        configMapper.updateById(config);
        return config;
    }

    @Transactional
    public void deleteConfig(Long id) {
        requiredConfig(id);
        configMapper.deleteById(id);
    }

    /** 独立看板，不依赖或修改旧 AdminService。 */
    public OperationsStatsVO stats() {
        long userCount = userMapper.selectCount(null);
        long archiveCount = archiveMapper.selectCount(null);
        long publishedArchives = archiveMapper.selectCount(Wrappers.<Archive>lambdaQuery()
                .eq(Archive::getStatus, ArchiveService.STATUS_PUBLISHED));
        long workCount = workMapper.selectCount(null);
        long approvedWorks = workMapper.selectCount(Wrappers.<Work>lambdaQuery()
                .eq(Work::getStatus, WorkService.STATUS_APPROVED));
        long pendingWorks = workMapper.selectCount(Wrappers.<Work>lambdaQuery()
                .eq(Work::getStatus, WorkService.STATUS_PENDING));
        long postCount = postMapper.selectCount(null);
        long publishedPosts = postMapper.selectCount(Wrappers.<Post>lambdaQuery()
                .eq(Post::getStatus, PostService.STATUS_PUBLISHED));
        long courseCount = courseMapper.selectCount(null);
        long aiTasks = aiTaskMapper.selectCount(null);
        long aiSuccess = aiTaskMapper.selectCount(Wrappers.<AiTask>lambdaQuery()
                .eq(AiTask::getStatus, "SUCCESS"));
        return new OperationsStatsVO(userCount, archiveCount, publishedArchives, workCount,
                approvedWorks, pendingWorks, postCount, publishedPosts, courseCount, aiTasks,
                aiSuccess, visitMapper.totalVisits(), visitMapper.totalVisitors(),
                visitMapper.todayVisits(), visitMapper.todayVisitors());
    }

    private void applyPlacement(OperationPlacement placement, PlacementRequest request) {
        validatePosition(request.position());
        if (TARGETS_WITH_ID.contains(request.targetType())) {
            if (request.targetId() == null) throw new BizException("内容跳转必须填写内容 id");
            requireTarget(request.targetType(), request.targetId());
        } else if (request.targetId() != null) {
            throw new BizException("当前跳转类型不应填写内容 id");
        }
        if ("EXTERNAL".equals(request.targetType()) && !hasText(request.linkUrl())) {
            throw new BizException("外部跳转必须填写链接");
        }
        if (request.startAt() != null && request.endAt() != null
                && !request.endAt().isAfter(request.startAt())) {
            throw new BizException("失效时间必须晚于生效时间");
        }
        placement.setPosition(request.position());
        placement.setTitle(request.title().trim());
        placement.setSubtitle(trim(request.subtitle()));
        placement.setImageUrl(normalizeUrl(request.imageUrl()));
        placement.setTargetType(request.targetType());
        placement.setTargetId(request.targetId());
        placement.setLinkUrl(normalizeUrl(request.linkUrl()));
        placement.setSort(request.sort() == null ? 0 : request.sort());
        placement.setEnabled(Boolean.FALSE.equals(request.enabled()) ? 0 : 1);
        placement.setStartAt(request.startAt());
        placement.setEndAt(request.endAt());
    }

    private void requireTarget(String type, Long id) {
        boolean exists = switch (type) {
            case "ARCHIVE" -> archiveMapper.selectById(id) != null;
            case "WORK" -> workMapper.selectById(id) != null;
            case "POST" -> postMapper.selectById(id) != null;
            case "COURSE" -> courseMapper.selectById(id) != null;
            default -> false;
        };
        if (!exists) throw new BizException(404, "运营位关联内容不存在");
    }

    private boolean isPublicTarget(OperationPlacement placement) {
        if ("NONE".equals(placement.getTargetType()) || "EXTERNAL".equals(placement.getTargetType())) {
            return true;
        }
        return switch (placement.getTargetType()) {
            case "ARCHIVE" -> {
                Archive value = archiveMapper.selectById(placement.getTargetId());
                yield value != null && ArchiveService.STATUS_PUBLISHED.equals(value.getStatus());
            }
            case "WORK" -> {
                Work value = workMapper.selectById(placement.getTargetId());
                yield value != null && WorkService.STATUS_APPROVED.equals(value.getStatus());
            }
            case "POST" -> {
                Post value = postMapper.selectById(placement.getTargetId());
                yield value != null && PostService.STATUS_PUBLISHED.equals(value.getStatus());
            }
            case "COURSE" -> {
                Course value = courseMapper.selectById(placement.getTargetId());
                yield value != null && "PUBLISHED".equals(value.getStatus());
            }
            default -> false;
        };
    }

    private void applyConfig(OperationConfig config, OperationConfigRequest request) {
        config.setConfigKey(request.key().trim());
        config.setConfigValue(request.value());
        config.setDescription(trim(request.description()));
        config.setIsPublic(Boolean.TRUE.equals(request.isPublic()) ? 1 : 0);
    }

    private void ensureKeyAvailable(String key, Long excludeId) {
        if (configMapper.selectCount(Wrappers.<OperationConfig>lambdaQuery()
                .eq(OperationConfig::getConfigKey, key.trim())
                .ne(excludeId != null, OperationConfig::getId, excludeId)) > 0) {
            throw new BizException(409, "配置键已存在");
        }
    }

    private OperationPlacement requiredPlacement(Long id) {
        OperationPlacement placement = placementMapper.selectById(id);
        if (placement == null) throw new BizException(404, "运营位不存在");
        return placement;
    }

    private OperationConfig requiredConfig(Long id) {
        OperationConfig config = configMapper.selectById(id);
        if (config == null) throw new BizException(404, "配置不存在");
        return config;
    }

    private void validatePosition(String position) {
        if (position == null || !POSITIONS.contains(position.trim())) {
            throw new BizException("运营位置不合法");
        }
    }

    private String normalizeUrl(String value) {
        String url = trim(value);
        if (url == null) return null;
        if (url.startsWith("//") || !(url.startsWith("https://") || url.startsWith("http://")
                || url.startsWith("/"))) {
            throw new BizException("链接仅支持 HTTP(S) 或站内绝对路径");
        }
        return url;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }
}
