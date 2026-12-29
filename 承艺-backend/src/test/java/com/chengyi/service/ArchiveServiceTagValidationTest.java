package com.chengyi.service;

import com.chengyi.common.BizException;
import com.chengyi.entity.Archive;
import com.chengyi.mapper.ArchiveMapper;
import com.chengyi.mapper.ArchiveStepMapper;
import com.chengyi.mapper.CraftCategoryMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.security.CurrentUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ArchiveServiceTagValidationTest {

    @Mock private ArchiveMapper archiveMapper;
    @Mock private ArchiveStepMapper stepMapper;
    @Mock private CraftCategoryMapper categoryMapper;
    @Mock private UserMapper userMapper;
    @Mock private CategoryService categoryService;
    @Mock private ArchiveTagService tagService;
    @Mock private ObjectMapper objectMapper;
    @Mock private StorageService storageService;

    private ArchiveService archiveService;
    private Archive archive;
    private CurrentUser owner;

    @BeforeEach
    void setUp() {
        archiveService = new ArchiveService(archiveMapper, stepMapper, categoryMapper, userMapper,
                categoryService, tagService, objectMapper, storageService);
        archive = new Archive();
        archive.setId(9L);
        archive.setCreatedBy(7L);
        archive.setCategoryId(1L);
        archive.setStatus(ArchiveService.STATUS_DRAFT);
        archive.setTags("剪纸,皮影");
        owner = new CurrentUser(7L, "MASTER");
    }

    @Test
    void submitRevalidatesEveryHistoricalCsvTagBeforeChangingStatus() {
        when(archiveMapper.selectById(9L)).thenReturn(archive);
        doThrow(new BizException("提交的标签不存在或已停用"))
                .when(tagService).requireActive(List.of("剪纸", "皮影"));

        BizException error = assertThrows(BizException.class, () -> archiveService.submit(9L, owner));

        assertEquals(400, error.getCode());
        assertEquals(ArchiveService.STATUS_DRAFT, archive.getStatus());
        verify(categoryService).requiredActive(1L);
        verify(tagService).requireActive(List.of("剪纸", "皮影"));
        verify(archiveMapper, never()).updateById(archive);
    }

    @Test
    void submitWithActiveTagsKeepsExistingWorkflow() {
        when(archiveMapper.selectById(9L)).thenReturn(archive);

        archiveService.submit(9L, owner);

        verify(tagService).requireActive(List.of("剪纸", "皮影"));
        assertEquals(ArchiveService.STATUS_PENDING, archive.getStatus());
        verify(archiveMapper).updateById(archive);
    }

    @Test
    void approvalDoesNotPublishTagsDisabledAfterSubmission() {
        archive.setStatus(ArchiveService.STATUS_PENDING);
        when(archiveMapper.selectById(9L)).thenReturn(archive);
        doThrow(new BizException("提交的标签不存在或已停用"))
                .when(tagService).requireActive(List.of("剪纸", "皮影"));

        assertThrows(BizException.class, () -> archiveService.audit(9L, 1L, true, null));

        assertEquals(ArchiveService.STATUS_PENDING, archive.getStatus());
        verify(archiveMapper, never()).updateById(archive);
    }
}
