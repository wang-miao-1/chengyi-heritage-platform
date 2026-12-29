package com.chengyi.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chengyi.common.BizException;
import com.chengyi.dto.ArchiveStepRequest;
import com.chengyi.dto.ArchiveVO;
import com.chengyi.dto.ArchiveVideoClipRequest;
import com.chengyi.dto.ArchiveVideoClipVO;
import com.chengyi.dto.CreateArchiveRequest;
import com.chengyi.dto.PageResult;
import com.chengyi.dto.PublicAuthorVO;
import com.chengyi.entity.Archive;
import com.chengyi.entity.ArchiveStep;
import com.chengyi.entity.CraftCategory;
import com.chengyi.entity.User;
import com.chengyi.mapper.ArchiveMapper;
import com.chengyi.mapper.ArchiveStepMapper;
import com.chengyi.mapper.CraftCategoryMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.security.CurrentUser;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class ArchiveService {

    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_PUBLISHED = "PUBLISHED";
    public static final String STATUS_REJECTED = "REJECTED";
    private static final int MAX_PAGE_SIZE = 50;
    private static final Set<String> STATUSES = Set.of(STATUS_DRAFT, STATUS_PENDING,
            STATUS_PUBLISHED, STATUS_REJECTED);
    private static final Pattern UNSAFE_HTML = Pattern.compile(
            "<\\s*(script|style|iframe|object|embed|link|meta)\\b|\\son[a-z]+\\s*=|"
                    + "javascript\\s*:|data\\s*:\\s*text/html|expression\\s*\\(",
            Pattern.CASE_INSENSITIVE);

    private final ArchiveMapper archiveMapper;
    private final ArchiveStepMapper stepMapper;
    private final CraftCategoryMapper categoryMapper;
    private final UserMapper userMapper;
    private final CategoryService categoryService;
    private final ArchiveTagService archiveTagService;
    private final ObjectMapper objectMapper;
    private final StorageService storageService;

    public ArchiveService(ArchiveMapper archiveMapper, ArchiveStepMapper stepMapper,
                          CraftCategoryMapper categoryMapper, UserMapper userMapper,
                          CategoryService categoryService, ArchiveTagService archiveTagService,
                          ObjectMapper objectMapper, StorageService storageService) {
        this.archiveMapper = archiveMapper;
        this.stepMapper = stepMapper;
        this.categoryMapper = categoryMapper;
        this.userMapper = userMapper;
        this.categoryService = categoryService;
        this.archiveTagService = archiveTagService;
        this.objectMapper = objectMapper;
        this.storageService = storageService;
    }

    /** 兼容旧版公开列表。 */
    public PageResult<ArchiveVO> page(int page, int size, String craftType, String keyword) {
        return page(page, size, craftType, keyword, null, null, null, null, "latest");
    }

    public PageResult<ArchiveVO> page(int page, int size, String craftType, String keyword,
                                      Long categoryId, String tag, String region, Long masterId,
                                      String sort) {
        LambdaQueryWrapper<Archive> query = Wrappers.<Archive>lambdaQuery()
                .eq(Archive::getStatus, STATUS_PUBLISHED)
                .eq(hasText(craftType), Archive::getCraftType, trim(craftType))
                .eq(hasText(region), Archive::getRegion, trim(region))
                .eq(masterId != null, Archive::getMasterId, masterId)
                .and(hasText(keyword), w -> w.like(Archive::getName, trim(keyword))
                        .or().like(Archive::getIntro, trim(keyword))
                        .or().like(Archive::getTags, trim(keyword)));
        if (categoryId != null) {
            categoryService.requiredActive(categoryId);
            query.in(Archive::getCategoryId, categoryService.descendantIds(categoryId, true));
        }
        if (hasText(tag)) {
            ArchiveTagService.applyExactCsvMatch(query, tag);
        }
        applySort(query, sort);
        Page<Archive> result = archiveMapper.selectPage(new Page<>(Math.max(page, 1), clampSize(size)), query);
        return new PageResult<>(toVOList(result.getRecords(), false), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    /** 已发布档案实际使用中的标签，避免筛选项出现“点了却没有任何结果”的死标签。 */
    public List<String> usedTags() {
        return archiveMapper.selectList(Wrappers.<Archive>lambdaQuery()
                        .select(Archive::getTags)
                        .eq(Archive::getStatus, STATUS_PUBLISHED)
                        .isNotNull(Archive::getTags))
                .stream()
                .flatMap(archive -> readTags(archive.getTags()).stream())
                .map(String::trim)
                .filter(tag -> !tag.isEmpty())
                .distinct()
                .sorted()
                .toList();
    }

    public PageResult<ArchiveVO> mine(CurrentUser user, String status, int page, int size) {
        validateStatus(status);
        Page<Archive> result = archiveMapper.selectPage(new Page<>(Math.max(page, 1), clampSize(size)),
                Wrappers.<Archive>lambdaQuery()
                        .eq(Archive::getCreatedBy, user.id())
                        .eq(hasText(status), Archive::getStatus, trim(status))
                        .orderByDesc(Archive::getId));
        return new PageResult<>(toVOList(result.getRecords(), false), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    public PageResult<ArchiveVO> adminPage(String status, int page, int size) {
        validateStatus(status);
        Page<Archive> result = archiveMapper.selectPage(new Page<>(Math.max(page, 1), clampSize(size)),
                Wrappers.<Archive>lambdaQuery()
                        .eq(hasText(status), Archive::getStatus, trim(status))
                        .orderByAsc(Archive::getStatus).orderByDesc(Archive::getId));
        return new PageResult<>(toVOList(result.getRecords(), false), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    public ArchiveVO detail(Long id) {
        return detail(id, null);
    }

    public ArchiveVO detail(Long id, CurrentUser viewer) {
        Archive archive = required(id);
        boolean privileged = viewer != null && ("ADMIN".equals(viewer.role())
                || viewer.id().equals(archive.getCreatedBy()));
        if (!STATUS_PUBLISHED.equals(archive.getStatus()) && !privileged) {
            throw new BizException(404, "档案不存在或未发布");
        }
        if (STATUS_PUBLISHED.equals(archive.getStatus())) {
            archiveMapper.update(null, Wrappers.<Archive>lambdaUpdate()
                    .eq(Archive::getId, id).setSql("view_count = view_count + 1"));
            archive.setViewCount((archive.getViewCount() == null ? 0 : archive.getViewCount()) + 1);
        }
        ArchiveVO vo = toVOList(List.of(archive), true).get(0);
        return new ArchiveVO(vo.id(), vo.name(), vo.craftType(), vo.categoryId(), vo.categoryName(),
                vo.intro(), vo.richContent(), vo.history(), vo.toolsMaterial(), vo.region(),
                vo.heritageLevel(), vo.coverUrl(), vo.coverVideoUrl(), vo.galleryUrls(), vo.videoClips(),
                vo.tags(), vo.masterId(), vo.master(), vo.status(), vo.reviewRemark(), vo.viewCount(),
                vo.createdBy(), vo.createdAt(), vo.updatedAt(), stepVOs(id));
    }

    public List<ArchiveVO> related(Long id, int limit) {
        Archive archive = required(id);
        if (!STATUS_PUBLISHED.equals(archive.getStatus())) {
            throw new BizException(404, "档案不存在或未发布");
        }
        int safeLimit = Math.min(Math.max(limit, 1), 12);
        LambdaQueryWrapper<Archive> query = Wrappers.<Archive>lambdaQuery()
                .eq(Archive::getStatus, STATUS_PUBLISHED)
                .ne(Archive::getId, id)
                .and(w -> w.eq(Archive::getCraftType, archive.getCraftType())
                        .or(hasText(archive.getRegion()), x -> x.eq(Archive::getRegion, archive.getRegion()))
                        .or(archive.getMasterId() != null,
                                x -> x.eq(Archive::getMasterId, archive.getMasterId())))
                .orderByDesc(Archive::getViewCount).orderByDesc(Archive::getId)
                .last("LIMIT " + safeLimit);
        return toVOList(archiveMapper.selectList(query), false);
    }

    @Transactional
    public ArchiveVO create(CurrentUser user, CreateArchiveRequest request) {
        requireEditor(user);
        validateRequest(request);
        Archive archive = new Archive();
        archive.setCreatedBy(user.id());
        archive.setStatus(STATUS_DRAFT);
        archive.setViewCount(0L);
        applyRequest(archive, request, user);
        archiveMapper.insert(archive);
        replaceSteps(archive.getId(), request.steps(), user.id());
        return detail(archive.getId(), user);
    }

    @Transactional
    public ArchiveVO update(Long id, CurrentUser user, CreateArchiveRequest request) {
        Archive archive = required(id);
        requireOwnerOrAdmin(archive, user);
        if (!"ADMIN".equals(user.role()) && STATUS_PENDING.equals(archive.getStatus())) {
            throw new BizException(409, "审核中的档案不可编辑");
        }
        validateRequest(request);
        applyRequest(archive, request, user);
        if (!"ADMIN".equals(user.role())) {
            archive.setStatus(STATUS_DRAFT);
            archive.setReviewRemark(null);
            archive.setReviewedBy(null);
            archive.setReviewedAt(null);
        }
        archiveMapper.updateById(archive);
        replaceSteps(id, request.steps(), archive.getCreatedBy());
        return detail(id, user);
    }

    @Transactional
    public ArchiveVO submit(Long id, CurrentUser user) {
        Archive archive = required(id);
        requireOwnerOrAdmin(archive, user);
        if (!Set.of(STATUS_DRAFT, STATUS_REJECTED).contains(archive.getStatus())) {
            throw new BizException(409, "仅草稿或已驳回档案可提交审核");
        }
        categoryService.requiredActive(archive.getCategoryId());
        archiveTagService.requireActive(readTags(archive.getTags()));
        archive.setStatus(STATUS_PENDING);
        archive.setReviewRemark(null);
        archive.setReviewedBy(null);
        archive.setReviewedAt(null);
        archiveMapper.updateById(archive);
        return detail(id, user);
    }

    @Transactional
    public ArchiveVO audit(Long id, Long adminId, boolean approved, String remark) {
        Archive archive = required(id);
        if (!STATUS_PENDING.equals(archive.getStatus())) {
            throw new BizException(409, "仅待审核档案可执行审核");
        }
        if (!approved && !hasText(remark)) {
            throw new BizException("驳回时必须填写审核意见");
        }
        if (approved) {
            categoryService.requiredActive(archive.getCategoryId());
            archiveTagService.requireActive(readTags(archive.getTags()));
        }
        archive.setStatus(approved ? STATUS_PUBLISHED : STATUS_REJECTED);
        archive.setReviewRemark(trim(remark));
        archive.setReviewedBy(adminId);
        archive.setReviewedAt(LocalDateTime.now());
        archiveMapper.updateById(archive);
        return detail(id, new CurrentUser(adminId, "ADMIN"));
    }

    @Transactional
    public void delete(Long id, CurrentUser user) {
        Archive archive = required(id);
        requireOwnerOrAdmin(archive, user);
        archiveMapper.deleteById(id);
    }

    private void applyRequest(Archive archive, CreateArchiveRequest request, CurrentUser user) {
        archive.setName(request.name().trim());
        archive.setCraftType(request.craftType().trim());
        archive.setCategoryId(request.categoryId());
        archive.setIntro(request.intro().trim());
        archive.setRichContent(trim(request.richContent()));
        archive.setHistory(trim(request.history()));
        archive.setToolsMaterial(trim(request.toolsMaterial()));
        archive.setRegion(trim(request.region()));
        archive.setHeritageLevel(trim(request.heritageLevel()));
        archive.setCoverUrl(normalizeUrl(request.coverUrl()));
        archive.setCoverVideoUrl(normalizeUrl(request.coverVideoUrl()));
        archive.setGalleryUrls(writeJson(normalizeUrls(request.galleryUrls())));
        archive.setVideoClips(writeJson(normalizeClips(request.videoClips())));
        archive.setTags(normalizeTags(request.tags()));
        archiveTagService.requireActive(readTags(archive.getTags()));
        Long masterId = "MASTER".equals(user.role()) ? user.id() : request.masterId();
        if (masterId != null) {
            User master = userMapper.selectById(masterId);
            if (master == null || !"MASTER".equals(master.getRole())) {
                throw new BizException("关联传承人不存在或角色不正确");
            }
        }
        archive.setMasterId(masterId);
    }

    private void validateRequest(CreateArchiveRequest request) {
        categoryService.requiredActive(request.categoryId());
        if (hasText(request.richContent()) && UNSAFE_HTML.matcher(request.richContent()).find()) {
            throw new BizException("富文本包含不安全的标签或属性");
        }
        Set<Integer> sequences = new HashSet<>();
        for (ArchiveStepRequest step : request.steps()) {
            if (!sequences.add(step.seq())) {
                throw new BizException("工序序号不能重复");
            }
            validateRange(step.startSeconds(), step.endSeconds());
            normalizeUrl(step.mediaUrl());
        }
        for (int i = 1; i <= request.steps().size(); i++) {
            if (!sequences.contains(i)) {
                throw new BizException("工序序号必须从 1 开始连续排列");
            }
        }
    }

    private void replaceSteps(Long archiveId, List<ArchiveStepRequest> requests, Long ownerId) {
        stepMapper.delete(Wrappers.<ArchiveStep>lambdaQuery().eq(ArchiveStep::getArchiveId, archiveId));
        List<ArchiveStepRequest> sorted = new ArrayList<>(requests);
        sorted.sort(Comparator.comparing(ArchiveStepRequest::seq));
        for (ArchiveStepRequest request : sorted) {
            if (request.mediaFileId() != null
                    && !ownerId.equals(storageService.get(request.mediaFileId()).getOwnerId())) {
                throw new BizException(403, "只能使用档案作者本人上传的工序媒体");
            }
            ArchiveStep step = new ArchiveStep();
            step.setArchiveId(archiveId);
            step.setSeq(request.seq());
            step.setTitle(request.title().trim());
            step.setContent(trim(request.content()));
            step.setStartSeconds(request.startSeconds());
            step.setEndSeconds(request.endSeconds());
            step.setMediaFileId(request.mediaFileId());
            step.setMediaUrl(normalizeUrl(request.mediaUrl()));
            stepMapper.insert(step);
        }
    }

    private List<ArchiveVO.StepVO> stepVOs(Long archiveId) {
        return stepMapper.selectList(Wrappers.<ArchiveStep>lambdaQuery()
                        .eq(ArchiveStep::getArchiveId, archiveId).orderByAsc(ArchiveStep::getSeq))
                .stream().map(s -> new ArchiveVO.StepVO(s.getSeq(), s.getTitle(), s.getContent(),
                        s.getStartSeconds(), s.getEndSeconds(), s.getMediaFileId(), s.getMediaUrl()))
                .toList();
    }

    private List<ArchiveVO> toVOList(List<Archive> archives, boolean detail) {
        if (archives.isEmpty()) {
            return List.of();
        }
        Set<Long> categoryIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        for (Archive archive : archives) {
            if (archive.getCategoryId() != null) categoryIds.add(archive.getCategoryId());
            if (archive.getMasterId() != null) userIds.add(archive.getMasterId());
        }
        Map<Long, String> categoryNames = new HashMap<>();
        if (!categoryIds.isEmpty()) {
            for (CraftCategory category : categoryMapper.selectBatchIds(categoryIds)) {
                categoryNames.put(category.getId(), category.getName());
            }
        }
        Map<Long, PublicAuthorVO> masters = new HashMap<>();
        if (!userIds.isEmpty()) {
            for (User user : userMapper.selectBatchIds(userIds)) {
                masters.put(user.getId(), publicAuthor(user));
            }
        }
        return archives.stream().map(a -> new ArchiveVO(a.getId(), a.getName(), a.getCraftType(),
                a.getCategoryId(), categoryNames.get(a.getCategoryId()), a.getIntro(),
                detail ? a.getRichContent() : null, detail ? a.getHistory() : null,
                detail ? a.getToolsMaterial() : null, a.getRegion(), a.getHeritageLevel(), a.getCoverUrl(),
                a.getCoverVideoUrl(), detail ? readStringList(a.getGalleryUrls()) : List.of(),
                detail ? readClips(a.getVideoClips()) : List.of(), readTags(a.getTags()), a.getMasterId(),
                masters.get(a.getMasterId()), a.getStatus(), a.getReviewRemark(),
                a.getViewCount() == null ? 0 : a.getViewCount(), a.getCreatedBy(), a.getCreatedAt(),
                a.getUpdatedAt(), null)).toList();
    }

    private List<ArchiveVideoClipVO> normalizeClips(List<ArchiveVideoClipRequest> clips) {
        if (clips == null) return List.of();
        return clips.stream().map(c -> {
            validateRange(c.startSeconds(), c.endSeconds());
            return new ArchiveVideoClipVO(c.title().trim(), normalizeUrl(c.url()),
                    c.startSeconds(), c.endSeconds(), c.sort() == null ? 0 : c.sort());
        }).sorted(Comparator.comparing(ArchiveVideoClipVO::sort)).toList();
    }

    private List<ArchiveVideoClipVO> readClips(String json) {
        if (!hasText(json)) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() { });
        } catch (Exception ex) {
            return List.of();
        }
    }

    private List<String> readStringList(String json) {
        if (!hasText(json)) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() { });
        } catch (Exception ex) {
            return List.of();
        }
    }

    private List<String> readTags(String tags) {
        if (!hasText(tags)) return List.of();
        return List.of(tags.split(","));
    }

    private String normalizeTags(List<String> tags) {
        if (tags == null) return null;
        Set<String> normalized = new LinkedHashSet<>();
        for (String tag : tags) {
            String value = tag == null ? "" : tag.trim();
            if (value.contains(",")) throw new BizException("标签不能包含逗号");
            if (!value.isEmpty()) normalized.add(value);
        }
        return normalized.isEmpty() ? null : String.join(",", normalized);
    }

    private List<String> normalizeUrls(List<String> urls) {
        if (urls == null) return List.of();
        return urls.stream().filter(Objects::nonNull).map(this::normalizeUrl).filter(Objects::nonNull).toList();
    }

    private String normalizeUrl(String url) {
        String value = trim(url);
        if (value == null) return null;
        if (value.startsWith("//") || !(value.startsWith("https://") || value.startsWith("http://")
                || value.startsWith("/"))) {
            throw new BizException("媒体地址仅支持 HTTP(S) 或站内绝对路径");
        }
        return value;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new BizException("媒体数据格式不正确");
        }
    }

    private void validateRange(Integer start, Integer end) {
        if (start != null && end != null && end < start) {
            throw new BizException("结束时间不能早于开始时间");
        }
    }

    private Archive required(Long id) {
        Archive archive = archiveMapper.selectById(id);
        if (archive == null) throw new BizException(404, "档案不存在");
        return archive;
    }

    private void requireEditor(CurrentUser user) {
        if (!Set.of("MASTER", "ADMIN").contains(user.role())) {
            throw new BizException(403, "仅传承人或管理员可维护档案");
        }
    }

    private void requireOwnerOrAdmin(Archive archive, CurrentUser user) {
        requireEditor(user);
        if (!"ADMIN".equals(user.role()) && !user.id().equals(archive.getCreatedBy())) {
            throw new BizException(403, "只能操作自己创建的档案");
        }
    }

    private void validateStatus(String status) {
        if (hasText(status) && !STATUSES.contains(trim(status))) {
            throw new BizException("档案状态不合法");
        }
    }

    private void applySort(LambdaQueryWrapper<Archive> query, String sort) {
        String value = hasText(sort) ? trim(sort).toLowerCase() : "latest";
        switch (value) {
            case "latest" -> query.orderByDesc(Archive::getId);
            case "hot", "views" -> query.orderByDesc(Archive::getViewCount).orderByDesc(Archive::getId);
            case "name" -> query.orderByAsc(Archive::getName).orderByAsc(Archive::getId);
            default -> throw new BizException("排序方式仅支持 latest、hot、views、name");
        }
    }

    private PublicAuthorVO publicAuthor(User user) {
        return new PublicAuthorVO(user.getId(), user.getNickname(), user.getAvatarUrl(),
                user.getBio(), user.getRole());
    }

    private int clampSize(int size) {
        return Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }
}
