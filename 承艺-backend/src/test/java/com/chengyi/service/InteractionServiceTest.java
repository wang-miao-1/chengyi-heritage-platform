package com.chengyi.service;

import com.chengyi.common.BizException;
import com.chengyi.dto.FavoriteVO;
import com.chengyi.dto.LikeInteractionVO;
import com.chengyi.dto.LikeVO;
import com.chengyi.entity.Archive;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InteractionServiceTest {

    @Mock private LikeRecordMapper likeRecordMapper;
    @Mock private FavoriteRecordMapper favoriteRecordMapper;
    @Mock private FavoriteFolderMapper favoriteFolderMapper;
    @Mock private PostMapper postMapper;
    @Mock private CommentMapper commentMapper;
    @Mock private WorkMapper workMapper;
    @Mock private ArchiveMapper archiveMapper;
    @Mock private CourseMapper courseMapper;

    private InteractionService interactionService;

    @BeforeEach
    void setUp() {
        interactionService = new InteractionService(likeRecordMapper, favoriteRecordMapper, favoriteFolderMapper,
                postMapper, commentMapper, workMapper, archiveMapper, courseMapper);
    }

    @Test
    void duplicateLikeInsertReturnsLikedWithoutIncrementingCounterAgain() {
        Post post = new Post();
        post.setId(1L);
        post.setStatus("PUBLISHED");
        when(postMapper.selectById(1L)).thenReturn(post);
        when(likeRecordMapper.selectOne(any())).thenReturn(null);
        doThrow(new DuplicateKeyException("Duplicate entry for key 'uk_user_target'"))
                .when(likeRecordMapper).insert(any(com.chengyi.entity.LikeRecord.class));
        when(likeRecordMapper.selectCount(any())).thenReturn(1L);

        LikeInteractionVO result = interactionService.toggleLike(9L, "POST", 1L);

        assertTrue(result.liked());
        assertEquals(1L, result.count());
        verify(postMapper, never()).update(any(), any());
    }

    @Test
    void interactionRejectsUnapprovedWorkBeforeWriting() {
        Work work = new Work();
        work.setId(2L);
        work.setStatus("PENDING");
        when(workMapper.selectById(2L)).thenReturn(work);

        BizException error = assertThrows(BizException.class,
                () -> interactionService.toggleFavorite(9L, "WORK", 2L));

        assertEquals(404, error.getCode());
        verifyNoInteractions(likeRecordMapper, favoriteRecordMapper);
    }

    @Test
    void courseLikeRejectsDraftBeforeWriting() {
        com.chengyi.entity.Course course = new com.chengyi.entity.Course();
        course.setId(5L);
        course.setStatus("DRAFT");
        when(courseMapper.selectById(5L)).thenReturn(course);

        BizException error = assertThrows(BizException.class,
                () -> interactionService.toggleLike(9L, "COURSE", 5L));

        assertEquals(404, error.getCode());
        verifyNoInteractions(likeRecordMapper, favoriteRecordMapper);
    }

    @Test
    void favoriteListAddsDisplayFieldsAndFiltersInvisibleTargets() {
        FavoriteRecord workFavorite = new FavoriteRecord();
        workFavorite.setId(11L);
        workFavorite.setTargetType("WORK");
        workFavorite.setTargetId(2L);
        FavoriteRecord archiveFavorite = new FavoriteRecord();
        archiveFavorite.setId(12L);
        archiveFavorite.setTargetType("ARCHIVE");
        archiveFavorite.setTargetId(3L);
        when(favoriteRecordMapper.selectList(any())).thenReturn(List.of(workFavorite, archiveFavorite));

        Work work = new Work();
        work.setId(2L);
        work.setStatus("APPROVED");
        work.setTitle("剪纸练习");
        work.setCoverUrl("/uploads/work-cover.png");
        when(workMapper.selectById(2L)).thenReturn(work);
        Archive archive = new Archive();
        archive.setId(3L);
        archive.setStatus("DRAFT");
        when(archiveMapper.selectById(3L)).thenReturn(archive);

        List<FavoriteVO> result = interactionService.myFavorites(9L, null);

        assertEquals(1, result.size());
        assertEquals("剪纸练习", result.get(0).title());
        assertEquals("/uploads/work-cover.png", result.get(0).imageUrl());
        assertEquals("WORK", result.get(0).targetType());
    }

    @Test
    void likeListAddsDisplayFieldsAndFiltersInvisibleTargets() {
        LikeRecord archiveLike = new LikeRecord();
        archiveLike.setId(21L);
        archiveLike.setTargetType("ARCHIVE");
        archiveLike.setTargetId(3L);
        LikeRecord workLike = new LikeRecord();
        workLike.setId(22L);
        workLike.setTargetType("WORK");
        workLike.setTargetId(2L);
        when(likeRecordMapper.selectList(any())).thenReturn(List.of(archiveLike, workLike));

        Archive archive = new Archive();
        archive.setId(3L);
        archive.setStatus("PUBLISHED");
        archive.setName("剪纸档案");
        archive.setCoverUrl("/uploads/archive-cover.png");
        when(archiveMapper.selectById(3L)).thenReturn(archive);
        Work work = new Work();
        work.setId(2L);
        work.setStatus("REJECTED");
        when(workMapper.selectById(2L)).thenReturn(work);

        List<LikeVO> result = interactionService.myLikes(9L, null);

        assertEquals(1, result.size());
        assertEquals("剪纸档案", result.get(0).title());
        assertEquals("/uploads/archive-cover.png", result.get(0).coverUrl());
        assertEquals(3L, result.get(0).targetId());
    }
}
