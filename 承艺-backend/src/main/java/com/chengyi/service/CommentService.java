package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.entity.Comment;
import com.chengyi.mapper.CommentMapper;
import com.chengyi.security.CurrentUser;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * CommentService —— 评论/回复业务
 */
@Service
public class CommentService {

    private final CommentMapper commentMapper;
    private final PostService postService;
    private final InteractionService interactionService;
    private final ApplicationEventPublisher eventPublisher;

    public CommentService(CommentMapper commentMapper, PostService postService,
                          InteractionService interactionService,
                          ApplicationEventPublisher eventPublisher) {
        this.commentMapper = commentMapper;
        this.postService = postService;
        this.interactionService = interactionService;
        this.eventPublisher = eventPublisher;
    }

    /** 按目标对象列出评论（按时间正序，便于前端渲染树） */
    public List<Comment> list(String targetType, Long targetId) {
        String type = interactionService.validateCommentTarget(targetType, targetId);
        return commentMapper.selectList(Wrappers.<Comment>lambdaQuery()
                .eq(Comment::getTargetType, type)
                .eq(Comment::getTargetId, targetId)
                .orderByAsc(Comment::getId));
    }

    /** 创建评论/回复 */
    @Transactional
    public Comment create(Long userId, String targetType, Long targetId,
                          Long parentId, Long replyToUserId, String content) {
        String type = interactionService.validateCommentTarget(targetType, targetId);
        if (parentId != null) {
            Comment parent = commentMapper.selectById(parentId);
            if (parent == null) {
                throw new BizException(404, "父评论不存在或已删除");
            }
            boolean sameTarget = type.equalsIgnoreCase(parent.getTargetType().trim())
                    && targetId.equals(parent.getTargetId());
            if (!sameTarget) {
                throw new BizException(400, "父评论必须属于同一评论对象");
            }
        }

        Comment comment = new Comment();
        comment.setTargetType(type);
        comment.setTargetId(targetId);
        comment.setUserId(userId);
        comment.setParentId(parentId);
        comment.setReplyToUserId(replyToUserId);
        comment.setContent(content == null ? null : content.trim());
        comment.setLikeCount(0);
        commentMapper.insert(comment);

        // 如果是帖子评论，更新帖子 comment_count
        if ("POST".equals(type)) {
            postService.incrCommentCount(targetId);
        }
        if (replyToUserId != null && !replyToUserId.equals(userId)) {
            eventPublisher.publishEvent(new UserNotificationEvent(
                    replyToUserId, "COMMENT", "你的评论收到新回复",
                    comment.getContent(), type, targetId));
        }
        return comment;
    }

    /** 删除评论：作者本人或管理员可删 */
    @Transactional
    public void delete(Long id, CurrentUser user) {
        Comment comment = commentMapper.selectById(id);
        if (comment == null) {
            throw new BizException(404, "评论不存在");
        }
        boolean isOwner = comment.getUserId().equals(user.id());
        boolean isAdmin = "ADMIN".equals(user.role());
        if (!isOwner && !isAdmin) {
            throw new BizException(403, "无权限删除该评论");
        }
        commentMapper.deleteById(id);

        // 如果是帖子评论，更新帖子 comment_count
        if ("POST".equals(comment.getTargetType())) {
            postService.decrCommentCount(comment.getTargetId());
        }
    }
}
