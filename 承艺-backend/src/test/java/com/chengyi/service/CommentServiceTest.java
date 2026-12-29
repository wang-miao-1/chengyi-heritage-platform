package com.chengyi.service;

import com.chengyi.common.BizException;
import com.chengyi.entity.Comment;
import com.chengyi.mapper.CommentMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    @Mock private CommentMapper commentMapper;
    @Mock private PostService postService;
    @Mock private InteractionService interactionService;
    @Mock private ApplicationEventPublisher eventPublisher;
    @InjectMocks private CommentService commentService;

    @Test
    void createRejectsParentFromAnotherTarget() {
        when(interactionService.validateCommentTarget("POST", 1L)).thenReturn("POST");
        Comment parent = new Comment();
        parent.setId(8L);
        parent.setTargetType("WORK");
        parent.setTargetId(1L);
        when(commentMapper.selectById(8L)).thenReturn(parent);

        BizException error = assertThrows(BizException.class,
                () -> commentService.create(9L, "POST", 1L, 8L, null, "回复"));

        assertEquals(400, error.getCode());
        verify(commentMapper, never()).insert(any(Comment.class));
    }

    @Test
    void createRejectsDeletedParent() {
        when(interactionService.validateCommentTarget("POST", 1L)).thenReturn("POST");
        when(commentMapper.selectById(8L)).thenReturn(null);

        BizException error = assertThrows(BizException.class,
                () -> commentService.create(9L, "POST", 1L, 8L, null, "回复"));

        assertEquals(404, error.getCode());
        verify(commentMapper, never()).insert(any(Comment.class));
    }
}
