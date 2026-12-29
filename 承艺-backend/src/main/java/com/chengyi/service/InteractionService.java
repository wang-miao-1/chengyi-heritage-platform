package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.dto.FavoriteFolderRequest;
import com.chengyi.dto.FavoriteFolderVO;
import com.chengyi.dto.FavoriteInteractionVO;
import com.chengyi.dto.FavoriteVO;
import com.chengyi.dto.InteractionStatusVO;
import com.chengyi.dto.LikeInteractionVO;
import com.chengyi.dto.LikeVO;
import com.chengyi.entity.Archive;
import com.chengyi.entity.Comment;
import com.chengyi.entity.Course;
import com.chengyi.entity.FavoriteFolder;
import com.chengyi.entity.FavoriteRecord;
import com.chengyi.entity.LikeRecord;
import com.chengyi.entity.Post;
import com.chengyi.entity.Work;
import com.chengyi.mapper.ArchiveMapper;
import com.chengyi.mapper.CommentMapper;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.FavoriteFolderMapper;
import com.chengyi.mapper.FavoriteRecordMapper;
import com.chengyi.mapper.LikeRecordMapper;
import com.chengyi.mapper.PostMapper;
import com.chengyi.mapper.WorkMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 点赞、收藏与互动目标可见性校验。 */
@Service
public class InteractionService {

    private static final Set<String> LIKE_TARGET_TYPES = Set.of("POST", "WORK", "ARCHIVE", "COMMENT", "COURSE");
    private static final Set<String> FAVORITE_TARGET_TYPES = Set.of("POST", "WORK", "ARCHIVE");
    private static final Set<String> COMMENT_TARGET_TYPES = Set.of("POST", "WORK", "ARCHIVE");
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final LikeRecordMapper likeRecordMapper;
    private final FavoriteRecordMapper favoriteRecordMapper;
    private final FavoriteFolderMapper favoriteFolderMapper;
    private final PostMapper postMapper;
    private final CommentMapper commentMapper;
    private final WorkMapper workMapper;
    private final ArchiveMapper archiveMapper;
    private final CourseMapper courseMapper;

    public InteractionService(LikeRecordMapper likeRecordMapper,
                              FavoriteRecordMapper favoriteRecordMapper,
                              FavoriteFolderMapper favoriteFolderMapper,
                              PostMapper postMapper,
                              CommentMapper commentMapper,
                              WorkMapper workMapper,
                              ArchiveMapper archiveMapper,
                              CourseMapper courseMapper) {
        this.likeRecordMapper = likeRecordMapper;
        this.favoriteRecordMapper = favoriteRecordMapper;
        this.favoriteFolderMapper = favoriteFolderMapper;
        this.postMapper = postMapper;
        this.commentMapper = commentMapper;
        this.workMapper = workMapper;
        this.archiveMapper = archiveMapper;
        this.courseMapper = courseMapper;
    }

    /** 切换点赞；并发重复插入或删除按同一最终状态幂等返回。 */
    @Transactional
    public LikeInteractionVO toggleLike(Long userId, String targetType, Long targetId) {
        String type = normalizeTargetType(targetType);
        Long id = validateTargetId(targetId);
        requireLikeTarget(type, id);

        LikeRecord existing = likeRecordMapper.selectOne(Wrappers.<LikeRecord>lambdaQuery()
                .eq(LikeRecord::getUserId, userId)
                .eq(LikeRecord::getTargetType, type)
                .eq(LikeRecord::getTargetId, id)
                .last("LIMIT 1"));

        if (existing != null) {
            int deleted = likeRecordMapper.deleteById(existing.getId());
            if (deleted > 0) {
                changeLikeCount(type, id, -1);
            }
            return new LikeInteractionVO(false, likeCount(type, id));
        }

        LikeRecord record = new LikeRecord();
        record.setUserId(userId);
        record.setTargetType(type);
        record.setTargetId(id);
        try {
            likeRecordMapper.insert(record);
        } catch (DuplicateKeyException ignored) {
            // 另一个并发请求已插入同一条记录，本次不重复增加计数。
            return new LikeInteractionVO(true, likeCount(type, id));
        }
        changeLikeCount(type, id, 1);
        return new LikeInteractionVO(true, likeCount(type, id));
    }

    /** 切换收藏；唯一键冲突表示并发请求已收藏，直接返回已收藏。 */
    @Transactional
    public FavoriteInteractionVO toggleFavorite(Long userId, String targetType, Long targetId) {
        String type = normalizeTargetType(targetType);
        Long id = validateTargetId(targetId);
        requireTargetType(type, FAVORITE_TARGET_TYPES, "该对象类型不支持收藏");
        requireVisibleTarget(type, id);

        FavoriteRecord existing = favoriteRecordMapper.selectOne(Wrappers.<FavoriteRecord>lambdaQuery()
                .eq(FavoriteRecord::getUserId, userId)
                .eq(FavoriteRecord::getTargetType, type)
                .eq(FavoriteRecord::getTargetId, id)
                .last("LIMIT 1"));

        if (existing != null) {
            favoriteRecordMapper.deleteById(existing.getId());
            return new FavoriteInteractionVO(false, favoriteCount(type, id));
        }

        FavoriteRecord record = new FavoriteRecord();
        record.setUserId(userId);
        record.setTargetType(type);
        record.setTargetId(id);
        try {
            favoriteRecordMapper.insert(record);
        } catch (DuplicateKeyException ignored) {
            return new FavoriteInteractionVO(true, favoriteCount(type, id));
        }
        return new FavoriteInteractionVO(true, favoriteCount(type, id));
    }

    public List<FavoriteFolderVO> favoriteFolders(Long userId) {
        return favoriteFolderMapper.selectList(Wrappers.<FavoriteFolder>lambdaQuery()
                        .eq(FavoriteFolder::getUserId, userId)
                        .orderByDesc(FavoriteFolder::getId))
                .stream()
                .map(folder -> new FavoriteFolderVO(folder.getId(), folder.getName(), folder.getCreatedAt()))
                .toList();
    }

    @Transactional
    public FavoriteFolderVO createFavoriteFolder(Long userId, FavoriteFolderRequest request) {
        FavoriteFolder folder = new FavoriteFolder();
        folder.setUserId(userId);
        folder.setName(normalizeFolderName(request.name()));
        folder.setCreatedAt(java.time.LocalDateTime.now());
        try {
            favoriteFolderMapper.insert(folder);
        } catch (DuplicateKeyException ex) {
            throw new BizException(409, "收藏夹名称已存在");
        }
        return new FavoriteFolderVO(folder.getId(), folder.getName(), folder.getCreatedAt());
    }

    @Transactional
    public FavoriteFolderVO updateFavoriteFolder(Long userId, Long folderId, FavoriteFolderRequest request) {
        FavoriteFolder folder = requireFavoriteFolder(userId, folderId);
        String name = normalizeFolderName(request.name());
        FavoriteFolder changes = new FavoriteFolder();
        changes.setName(name);
        try {
            favoriteFolderMapper.update(changes, Wrappers.<FavoriteFolder>lambdaUpdate()
                    .eq(FavoriteFolder::getId, folderId)
                    .eq(FavoriteFolder::getUserId, userId));
        } catch (DuplicateKeyException ex) {
            throw new BizException(409, "收藏夹名称已存在");
        }
        return new FavoriteFolderVO(folder.getId(), name, folder.getCreatedAt());
    }

    /** 外键 ON DELETE SET NULL 负责把夹内收藏移到未分组，不删除收藏本身。 */
    @Transactional
    public void deleteFavoriteFolder(Long userId, Long folderId) {
        requireFavoriteFolder(userId, folderId);
        favoriteFolderMapper.delete(Wrappers.<FavoriteFolder>lambdaQuery()
                .eq(FavoriteFolder::getId, folderId)
                .eq(FavoriteFolder::getUserId, userId));
    }

    /** folderId 为 null 表示移出分组；收藏与目标文件夹均须属于当前用户。 */
    @Transactional
    public void moveFavorites(Long userId, List<Long> favoriteIds, Long folderId) {
        if (folderId != null) {
            requireFavoriteFolder(userId, folderId);
        }
        if (favoriteIds == null || favoriteIds.isEmpty()) {
            throw new BizException(400, "收藏 id 列表不能为空");
        }
        if (favoriteIds.size() > 100) {
            throw new BizException(400, "单次最多移动 100 条收藏");
        }
        Set<Long> ids = new LinkedHashSet<>();
        for (Long favoriteId : favoriteIds) {
            if (favoriteId == null || favoriteId <= 0) {
                throw new BizException(400, "收藏 id 必须为正数");
            }
            ids.add(favoriteId);
        }

        List<FavoriteRecord> records = favoriteRecordMapper.selectList(Wrappers.<FavoriteRecord>lambdaQuery()
                .eq(FavoriteRecord::getUserId, userId)
                .in(FavoriteRecord::getId, ids));
        Set<Long> foundIds = new LinkedHashSet<>();
        for (FavoriteRecord record : records) {
            foundIds.add(record.getId());
            String type = normalizeTargetType(record.getTargetType());
            requireTargetType(type, FAVORITE_TARGET_TYPES, "该对象类型不支持收藏");
            requireVisibleTarget(type, record.getTargetId());
        }
        if (!foundIds.equals(ids)) {
            throw new BizException(404, "部分收藏不存在或不属于当前用户");
        }

        favoriteRecordMapper.update(null, Wrappers.<FavoriteRecord>update()
                .eq("user_id", userId)
                .in("id", ids)
                .set("folder_id", folderId));
    }

    /** 批量查询当前用户状态，并校验所有目标仍然公开可见。 */
    public Map<Long, InteractionStatusVO> status(Long userId, String targetType, List<Long> targetIds) {
        String type = normalizeTargetType(targetType);
        requireTargetType(type, LIKE_TARGET_TYPES, "该对象类型不支持互动状态查询");
        if (targetIds == null || targetIds.isEmpty()) {
            throw new BizException(400, "对象 id 列表不能为空");
        }
        if (targetIds.size() > 100) {
            throw new BizException(400, "单次最多查询 100 个对象");
        }

        Set<Long> ids = new LinkedHashSet<>();
        for (Long targetId : targetIds) {
            Long id = validateTargetId(targetId);
            requireLikeTarget(type, id);
            ids.add(id);
        }

        List<LikeRecord> likes = likeRecordMapper.selectList(Wrappers.<LikeRecord>lambdaQuery()
                .eq(LikeRecord::getUserId, userId)
                .eq(LikeRecord::getTargetType, type)
                .in(LikeRecord::getTargetId, ids));
        Set<Long> likedIds = likes.stream().map(LikeRecord::getTargetId).collect(java.util.stream.Collectors.toSet());

        Set<Long> favoritedIds = Set.of();
        if (FAVORITE_TARGET_TYPES.contains(type)) {
            List<FavoriteRecord> favorites = favoriteRecordMapper.selectList(Wrappers.<FavoriteRecord>lambdaQuery()
                    .eq(FavoriteRecord::getUserId, userId)
                    .eq(FavoriteRecord::getTargetType, type)
                    .in(FavoriteRecord::getTargetId, ids));
            favoritedIds = favorites.stream().map(FavoriteRecord::getTargetId)
                    .collect(java.util.stream.Collectors.toSet());
        }

        Map<Long, InteractionStatusVO> result = new LinkedHashMap<>();
        for (Long id : ids) {
            result.put(id, new InteractionStatusVO(likedIds.contains(id), favoritedIds.contains(id)));
        }
        return result;
    }

    public boolean isLiked(Long userId, String targetType, Long targetId) {
        String type = normalizeTargetType(targetType);
        Long id = validateTargetId(targetId);
        requireLikeTarget(type, id);
        return likeRecordMapper.selectCount(Wrappers.<LikeRecord>lambdaQuery()
                .eq(LikeRecord::getUserId, userId)
                .eq(LikeRecord::getTargetType, type)
                .eq(LikeRecord::getTargetId, id)) > 0;
    }

    public boolean isFavorited(Long userId, String targetType, Long targetId) {
        String type = normalizeTargetType(targetType);
        Long id = validateTargetId(targetId);
        requireTargetType(type, FAVORITE_TARGET_TYPES, "该对象类型不支持收藏");
        requireVisibleTarget(type, id);
        return favoriteRecordMapper.selectCount(Wrappers.<FavoriteRecord>lambdaQuery()
                .eq(FavoriteRecord::getUserId, userId)
                .eq(FavoriteRecord::getTargetType, type)
                .eq(FavoriteRecord::getTargetId, id)) > 0;
    }

    /** 我的收藏：补充标题与封面，并静默过滤已删除或转为不可见的目标。 */
    public List<FavoriteVO> myFavorites(Long userId, String targetType) {
        return myFavorites(userId, targetType, null);
    }

    /** 指定 folderId 时仅查看当前用户该收藏夹内的收藏。 */
    public List<FavoriteVO> myFavorites(Long userId, String targetType, Long folderId) {
        if (folderId != null) {
            requireFavoriteFolder(userId, folderId);
        }
        String type = null;
        if (targetType != null && !targetType.isBlank()) {
            type = normalizeTargetType(targetType);
            requireTargetType(type, FAVORITE_TARGET_TYPES, "该对象类型不支持收藏");
        }
        List<FavoriteRecord> records = favoriteRecordMapper.selectList(Wrappers.<FavoriteRecord>lambdaQuery()
                .eq(FavoriteRecord::getUserId, userId)
                .eq(type != null, FavoriteRecord::getTargetType, type)
                .eq(folderId != null, FavoriteRecord::getFolderId, folderId)
                .orderByDesc(FavoriteRecord::getId));

        return records.stream().map(record -> {
                    if (!FAVORITE_TARGET_TYPES.contains(normalizeTargetType(record.getTargetType()))) {
                        return null;
                    }
                    TargetInfo target = loadVisibleTarget(record.getTargetType(), record.getTargetId());
                    if (target == null) {
                        return null;
                    }
                    return new FavoriteVO(record.getId(), target.type(), target.id(), target.title(),
                            target.imageUrl(), target.imageUrl(), record.getCreatedAt());
                })
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    /** 我的点赞：与收藏一致补充公开展示信息，并过滤不可见目标。 */
    public List<LikeVO> myLikes(Long userId, String targetType) {
        String type = null;
        if (targetType != null && !targetType.isBlank()) {
            type = normalizeTargetType(targetType);
            requireTargetType(type, LIKE_TARGET_TYPES, "该对象类型不支持点赞");
        }
        List<LikeRecord> records = likeRecordMapper.selectList(Wrappers.<LikeRecord>lambdaQuery()
                .eq(LikeRecord::getUserId, userId)
                .eq(type != null, LikeRecord::getTargetType, type)
                .orderByDesc(LikeRecord::getId));

        return records.stream().map(record -> {
                    if (!LIKE_TARGET_TYPES.contains(normalizeTargetType(record.getTargetType()))) {
                        return null;
                    }
                    TargetInfo target = loadVisibleLikeTarget(record.getTargetType(), record.getTargetId());
                    if (target == null) {
                        return null;
                    }
                    return new LikeVO(record.getId(), target.type(), target.id(), target.title(),
                            target.imageUrl(), target.imageUrl(), record.getCreatedAt());
                })
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    /** 评论模块共用的目标类型、存在性与公开状态校验。 */
    public String validateCommentTarget(String targetType, Long targetId) {
        String type = normalizeTargetType(targetType);
        Long id = validateTargetId(targetId);
        requireTargetType(type, COMMENT_TARGET_TYPES, "该对象类型不支持评论");
        requireVisibleTarget(type, id);
        return type;
    }

    private FavoriteFolder requireFavoriteFolder(Long userId, Long folderId) {
        if (folderId == null || folderId <= 0) {
            throw new BizException(400, "收藏夹 id 必须为正数");
        }
        FavoriteFolder folder = favoriteFolderMapper.selectOne(Wrappers.<FavoriteFolder>lambdaQuery()
                .eq(FavoriteFolder::getId, folderId)
                .eq(FavoriteFolder::getUserId, userId)
                .last("LIMIT 1"));
        if (folder == null) {
            throw new BizException(404, "收藏夹不存在或不属于当前用户");
        }
        return folder;
    }

    private String normalizeFolderName(String rawName) {
        String name = rawName == null ? "" : rawName.trim();
        if (name.isEmpty() || name.length() > 30) {
            throw new BizException(400, "收藏夹名称须为 1～30 个字符");
        }
        return name;
    }

    private void requireLikeTarget(String type, Long id) {
        requireTargetType(type, LIKE_TARGET_TYPES, "该对象类型不支持点赞");
        if (loadVisibleLikeTarget(type, id) == null) {
            throw new BizException(404, "目标不存在或当前不可见");
        }
    }

    private TargetInfo loadVisibleLikeTarget(String targetType, Long targetId) {
        String type = normalizeTargetType(targetType);
        Long id = validateTargetId(targetId);
        if (!"COMMENT".equals(type)) {
            return loadVisibleTarget(type, id);
        }
        Comment comment = commentMapper.selectById(id);
        if (comment == null) {
            return null;
        }
        // 评论公开性继承其所属目标，卡片封面也沿用所属目标封面。
        String parentType = normalizeTargetType(comment.getTargetType());
        if (!COMMENT_TARGET_TYPES.contains(parentType)) {
            return null;
        }
        TargetInfo parent = loadVisibleTarget(parentType, comment.getTargetId());
        return parent == null ? null
                : new TargetInfo(type, id, abbreviate(comment.getContent()), parent.imageUrl());
    }

    private void requireVisibleTarget(String type, Long id) {
        if (loadVisibleTarget(type, id) == null) {
            throw new BizException(404, "目标不存在或当前不可见");
        }
    }

    private TargetInfo loadVisibleTarget(String targetType, Long targetId) {
        String type = normalizeTargetType(targetType);
        Long id = validateTargetId(targetId);
        return switch (type) {
            case "POST" -> {
                Post post = postMapper.selectById(id);
                yield post == null || !PostService.STATUS_PUBLISHED.equals(post.getStatus()) ? null
                        : new TargetInfo(type, id, abbreviate(post.getContent()), firstImage(post.getImageUrls()));
            }
            case "WORK" -> {
                Work work = workMapper.selectById(id);
                if (work == null || !WorkService.STATUS_APPROVED.equals(work.getStatus())) {
                    yield null;
                }
                String image = work.getCoverUrl() == null || work.getCoverUrl().isBlank()
                        ? work.getImageUrl() : work.getCoverUrl();
                yield new TargetInfo(type, id, work.getTitle(), image);
            }
            case "ARCHIVE" -> {
                Archive archive = archiveMapper.selectById(id);
                yield archive == null || !"PUBLISHED".equals(archive.getStatus()) ? null
                        : new TargetInfo(type, id, archive.getName(), archive.getCoverUrl());
            }
            case "COURSE" -> {
                Course course = courseMapper.selectById(id);
                yield course == null || !"PUBLISHED".equals(course.getStatus()) ? null
                        : new TargetInfo(type, id, course.getTitle(), course.getCoverUrl());
            }
            default -> null;
        };
    }

    private String normalizeTargetType(String targetType) {
        if (targetType == null || targetType.isBlank()) {
            throw new BizException(400, "请指定对象类型");
        }
        return targetType.trim().toUpperCase(Locale.ROOT);
    }

    private Long validateTargetId(Long targetId) {
        if (targetId == null || targetId <= 0) {
            throw new BizException(400, "对象 id 必须为正数");
        }
        return targetId;
    }

    private void requireTargetType(String type, Set<String> allowed, String message) {
        if (!allowed.contains(type)) {
            throw new BizException(400, message);
        }
    }

    private long likeCount(String type, Long id) {
        Long count = likeRecordMapper.selectCount(Wrappers.<LikeRecord>lambdaQuery()
                .eq(LikeRecord::getTargetType, type)
                .eq(LikeRecord::getTargetId, id));
        return count == null ? 0L : count;
    }

    private long favoriteCount(String type, Long id) {
        Long count = favoriteRecordMapper.selectCount(Wrappers.<FavoriteRecord>lambdaQuery()
                .eq(FavoriteRecord::getTargetType, type)
                .eq(FavoriteRecord::getTargetId, id));
        return count == null ? 0L : count;
    }

    private void changeLikeCount(String targetType, Long targetId, int delta) {
        String expression = delta > 0 ? "like_count = like_count + 1"
                : "like_count = GREATEST(like_count - 1, 0)";
        switch (targetType) {
            case "POST" -> postMapper.update(null, Wrappers.<Post>lambdaUpdate()
                    .eq(Post::getId, targetId)
                    .setSql(expression));
            case "COMMENT" -> commentMapper.update(null, Wrappers.<Comment>lambdaUpdate()
                    .eq(Comment::getId, targetId)
                    .setSql(expression));
            case "WORK" -> workMapper.update(null, Wrappers.<Work>lambdaUpdate()
                    .eq(Work::getId, targetId)
                    .setSql(expression));
            case "COURSE" -> courseMapper.update(null, Wrappers.<Course>lambdaUpdate()
                    .eq(Course::getId, targetId)
                    .setSql(expression));
            default -> { /* ARCHIVE 没有 like_count 字段，以点赞记录数为准。 */ }
        }
    }

    private String firstImage(String imageUrls) {
        if (imageUrls == null || imageUrls.isBlank()) {
            return null;
        }
        String value = imageUrls.trim();
        try {
            JsonNode node = OBJECT_MAPPER.readTree(value);
            if (node.isArray() && !node.isEmpty()) {
                return node.get(0).asText();
            }
            if (node.isTextual()) {
                return node.asText();
            }
        } catch (Exception ignored) {
            return value;
        }
        return null;
    }

    private String abbreviate(String content) {
        if (content == null) {
            return null;
        }
        String value = content.trim();
        return value.length() <= 80 ? value : value.substring(0, 80);
    }

    private record TargetInfo(String type, Long id, String title, String imageUrl) {
    }
}
