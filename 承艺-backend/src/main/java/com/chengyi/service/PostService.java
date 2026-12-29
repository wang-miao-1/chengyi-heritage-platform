package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chengyi.common.BizException;
import com.chengyi.dto.CreatePostRequest;
import com.chengyi.dto.PageResult;
import com.chengyi.dto.PostVO;
import com.chengyi.dto.PublicAuthorVO;
import com.chengyi.dto.TopicVO;
import com.chengyi.entity.Post;
import com.chengyi.entity.User;
import com.chengyi.mapper.PostMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.security.CurrentUser;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class PostService {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_PUBLISHED = "PUBLISHED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_HIDDEN = "HIDDEN";
    private static final Set<String> STATUSES = Set.of(STATUS_PENDING, STATUS_PUBLISHED,
            STATUS_REJECTED, STATUS_HIDDEN);

    private final PostMapper postMapper;
    private final UserMapper userMapper;
    private final ObjectMapper objectMapper;
    private final PointsService pointsService;

    public PostService(PostMapper postMapper, UserMapper userMapper, ObjectMapper objectMapper,
                       PointsService pointsService) {
        this.postMapper = postMapper;
        this.userMapper = userMapper;
        this.objectMapper = objectMapper;
        this.pointsService = pointsService;
    }

    public PageResult<PostVO> feed(int page, int size, String topic) {
        return feed(page, size, topic, null);
    }

    public PageResult<PostVO> feed(int page, int size, String topic, String keyword) {
        Page<Post> result = postMapper.selectPage(new Page<>(Math.max(page, 1), clampSize(size)),
                Wrappers.<Post>lambdaQuery()
                        .eq(Post::getStatus, STATUS_PUBLISHED)
                        .eq(hasText(topic), Post::getTopic, normalizeTopic(topic))
                        .like(hasText(keyword), Post::getContent, trim(keyword))
                        .orderByDesc(Post::getId));
        return new PageResult<>(toVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    public PageResult<PostVO> mine(Long userId, String status, int page, int size) {
        validateStatus(status);
        Page<Post> result = postMapper.selectPage(new Page<>(Math.max(page, 1), clampSize(size)),
                Wrappers.<Post>lambdaQuery().eq(Post::getUserId, userId)
                        .eq(hasText(status), Post::getStatus, trim(status)).orderByDesc(Post::getId));
        return new PageResult<>(toVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    public PageResult<PostVO> adminPage(String status, int page, int size) {
        validateStatus(status);
        Page<Post> result = postMapper.selectPage(new Page<>(Math.max(page, 1), clampSize(size)),
                Wrappers.<Post>lambdaQuery().eq(hasText(status), Post::getStatus, trim(status))
                        .orderByDesc(Post::getId));
        return new PageResult<>(toVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    public List<TopicVO> topics() {
        return postMapper.publishedTopics();
    }

    public PostVO detail(Long id) {
        return detail(id, null);
    }

    public PostVO detail(Long id, CurrentUser viewer) {
        Post post = required(id);
        boolean privileged = viewer != null && ("ADMIN".equals(viewer.role())
                || viewer.id().equals(post.getUserId()));
        if (!STATUS_PUBLISHED.equals(post.getStatus()) && !privileged) {
            throw new BizException(404, "动态不存在或尚未公开");
        }
        if (STATUS_PUBLISHED.equals(post.getStatus())) {
            postMapper.update(null, Wrappers.<Post>lambdaUpdate().eq(Post::getId, id)
                    .setSql("view_count = view_count + 1"));
            post.setViewCount((post.getViewCount() == null ? 0 : post.getViewCount()) + 1);
        }
        return toVOList(List.of(post)).get(0);
    }

    @Transactional
    public PostVO create(Long userId, CreatePostRequest request) {
        Post post = new Post();
        post.setUserId(userId);
        post.setStatus(STATUS_PENDING);
        post.setLikeCount(0);
        post.setCommentCount(0);
        post.setViewCount(0L);
        applyRequest(post, request);
        postMapper.insert(post);
        return toVOList(List.of(post)).get(0);
    }

    @Transactional
    public PostVO update(Long id, CurrentUser user, CreatePostRequest request) {
        Post post = required(id);
        requireOwnerOrAdmin(post, user);
        if (!"ADMIN".equals(user.role()) && STATUS_PENDING.equals(post.getStatus())) {
            throw new BizException(409, "审核中的动态不可编辑");
        }
        applyRequest(post, request);
        if (!"ADMIN".equals(user.role())) {
            post.setStatus(STATUS_PENDING);
            post.setReviewRemark(null);
            post.setReviewedBy(null);
            post.setReviewedAt(null);
        }
        postMapper.updateById(post);
        return toVOList(List.of(post)).get(0);
    }

    @Transactional
    public PostVO audit(Long id, Long adminId, boolean approved, String remark) {
        Post post = required(id);
        if (!STATUS_PENDING.equals(post.getStatus())) {
            throw new BizException(409, "仅待审核动态可执行审核");
        }
        if (!approved && !hasText(remark)) {
            throw new BizException("驳回时必须填写审核意见");
        }
        post.setStatus(approved ? STATUS_PUBLISHED : STATUS_REJECTED);
        post.setReviewRemark(trim(remark));
        post.setReviewedBy(adminId);
        post.setReviewedAt(LocalDateTime.now());
        postMapper.updateById(post);
        if (approved) {
            pointsService.addPoints(post.getUserId(), 15, "动态审核通过", "POST", post.getId());
            pointsService.grantBadge(post.getUserId(), "FIRST_POST");
        }
        return toVOList(List.of(post)).get(0);
    }

    @Transactional
    public PostVO updateVisibility(Long id, String status) {
        if (!Set.of(STATUS_PUBLISHED, STATUS_HIDDEN).contains(status)) {
            throw new BizException("公开状态不合法");
        }
        Post post = required(id);
        if (STATUS_PENDING.equals(post.getStatus())) {
            throw new BizException(409, "待审核动态请先完成审核");
        }
        post.setStatus(status);
        postMapper.updateById(post);
        return toVOList(List.of(post)).get(0);
    }

    @Transactional
    public void delete(Long id, CurrentUser user) {
        Post post = required(id);
        requireOwnerOrAdmin(post, user);
        postMapper.deleteById(id);
    }

    public void incrLikeCount(Long postId) {
        postMapper.update(null, Wrappers.<Post>lambdaUpdate().eq(Post::getId, postId)
                .setSql("like_count = like_count + 1"));
    }

    public void decrLikeCount(Long postId) {
        postMapper.update(null, Wrappers.<Post>lambdaUpdate().eq(Post::getId, postId)
                .setSql("like_count = GREATEST(like_count - 1, 0)"));
    }

    public void incrCommentCount(Long postId) {
        postMapper.update(null, Wrappers.<Post>lambdaUpdate().eq(Post::getId, postId)
                .setSql("comment_count = comment_count + 1"));
    }

    public void decrCommentCount(Long postId) {
        postMapper.update(null, Wrappers.<Post>lambdaUpdate().eq(Post::getId, postId)
                .setSql("comment_count = GREATEST(comment_count - 1, 0)"));
    }

    private void applyRequest(Post post, CreatePostRequest request) {
        post.setContent(request.content().trim());
        post.setImageUrls(writeJson(normalizeUrls(request.imageUrls())));
        post.setTopic(normalizeTopic(request.topic()));
    }

    private List<PostVO> toVOList(List<Post> posts) {
        if (posts.isEmpty()) return List.of();
        Set<Long> userIds = new HashSet<>();
        posts.forEach(post -> userIds.add(post.getUserId()));
        Map<Long, PublicAuthorVO> authors = new HashMap<>();
        if (!userIds.isEmpty()) {
            userMapper.selectBatchIds(userIds).forEach(user -> authors.put(user.getId(),
                    new PublicAuthorVO(user.getId(), user.getNickname(), user.getAvatarUrl(),
                            user.getBio(), user.getRole())));
        }
        return posts.stream().map(post -> new PostVO(post.getId(), post.getUserId(), post.getContent(),
                readImages(post.getImageUrls()), post.getTopic(), post.getStatus(), post.getReviewRemark(),
                post.getLikeCount(), post.getCommentCount(), post.getViewCount() == null ? 0 : post.getViewCount(),
                post.getCreatedAt(), post.getUpdatedAt(), authors.get(post.getUserId()))).toList();
    }

    private List<String> normalizeUrls(List<String> urls) {
        if (urls == null) return List.of();
        return urls.stream().filter(this::hasText).map(url -> {
            String value = url.trim();
            if (value.startsWith("//") || !(value.startsWith("https://") || value.startsWith("http://")
                    || value.startsWith("/"))) {
                throw new BizException("图片地址仅支持 HTTP(S) 或站内绝对路径");
            }
            return value;
        }).toList();
    }

    private List<String> readImages(String json) {
        if (!hasText(json)) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() { });
        } catch (Exception ex) {
            // 兼容 V12 之前逗号分隔的历史图片数据。
            return List.of(json.split(","));
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new BizException("图片数据格式不正确");
        }
    }

    private Post required(Long id) {
        Post post = postMapper.selectById(id);
        if (post == null) throw new BizException(404, "动态不存在");
        return post;
    }

    private void requireOwnerOrAdmin(Post post, CurrentUser user) {
        if (!"ADMIN".equals(user.role()) && !user.id().equals(post.getUserId())) {
            throw new BizException(403, "只能操作自己的动态");
        }
    }

    private void validateStatus(String status) {
        if (hasText(status) && !STATUSES.contains(trim(status))) {
            throw new BizException("动态状态不合法");
        }
    }

    private String normalizeTopic(String topic) {
        if (!hasText(topic)) return null;
        String value = topic.trim();
        return value.startsWith("#") ? value.substring(1).trim() : value;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private int clampSize(int size) {
        return Math.min(Math.max(size, 1), 50);
    }
}
