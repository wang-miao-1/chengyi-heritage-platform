package com.chengyi.service;

import com.chengyi.common.BizException;
import com.chengyi.entity.Archive;
import com.chengyi.entity.FavoriteFolder;
import com.chengyi.entity.FavoriteRecord;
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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InteractionFolderServiceTest {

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
    void folderListingRejectsFolderOwnedByAnotherUser() {
        when(favoriteFolderMapper.selectOne(any())).thenReturn(null);

        BizException error = assertThrows(BizException.class,
                () -> interactionService.myFavorites(9L, null, 5L));

        assertEquals(404, error.getCode());
        verifyNoInteractions(favoriteRecordMapper);
    }

    @Test
    void movingFavoritesChecksVisibilityAndUpdatesOwnedRecords() {
        FavoriteFolder folder = new FavoriteFolder();
        folder.setId(5L);
        folder.setUserId(9L);
        when(favoriteFolderMapper.selectOne(any())).thenReturn(folder);

        FavoriteRecord favorite = new FavoriteRecord();
        favorite.setId(11L);
        favorite.setUserId(9L);
        favorite.setTargetType("WORK");
        favorite.setTargetId(2L);
        when(favoriteRecordMapper.selectList(any())).thenReturn(List.of(favorite));
        Work work = new Work();
        work.setId(2L);
        work.setStatus("APPROVED");
        when(workMapper.selectById(2L)).thenReturn(work);

        interactionService.moveFavorites(9L, List.of(11L), 5L);

        verify(favoriteRecordMapper).update(isNull(), any());
    }

    @Test
    void invisibleFavoriteTargetCannotBeMoved() {
        FavoriteRecord favorite = new FavoriteRecord();
        favorite.setId(11L);
        favorite.setUserId(9L);
        favorite.setTargetType("ARCHIVE");
        favorite.setTargetId(3L);
        when(favoriteRecordMapper.selectList(any())).thenReturn(List.of(favorite));
        Archive archive = new Archive();
        archive.setId(3L);
        archive.setStatus("DRAFT");
        when(archiveMapper.selectById(3L)).thenReturn(archive);

        BizException error = assertThrows(BizException.class,
                () -> interactionService.moveFavorites(9L, List.of(11L), null));

        assertEquals(404, error.getCode());
        verify(favoriteRecordMapper, never()).update(isNull(), any());
    }

    @Test
    void deletingFolderNeverDeletesFavoriteRecords() {
        FavoriteFolder folder = new FavoriteFolder();
        folder.setId(5L);
        folder.setUserId(9L);
        when(favoriteFolderMapper.selectOne(any())).thenReturn(folder);

        interactionService.deleteFavoriteFolder(9L, 5L);

        verify(favoriteFolderMapper).delete(any());
        verifyNoInteractions(favoriteRecordMapper);
    }
}
