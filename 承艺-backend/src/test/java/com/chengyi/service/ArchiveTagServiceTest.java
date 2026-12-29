package com.chengyi.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.chengyi.common.BizException;
import com.chengyi.controller.AdminContentController;
import com.chengyi.dto.TagRequest;
import com.chengyi.entity.Archive;
import com.chengyi.entity.ArchiveTag;
import com.chengyi.mapper.ArchiveMapper;
import com.chengyi.mapper.ArchiveTagMapper;
import com.chengyi.security.RequireAdmin;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ArchiveTagServiceTest {

    @Mock private ArchiveTagMapper tagMapper;
    @Mock private ArchiveMapper archiveMapper;

    private ArchiveTagService service;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), Archive.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), ArchiveTag.class);
        service = new ArchiveTagService(tagMapper, archiveMapper);
    }

    @Test
    void adminControllerRequiresRealAdminRole() {
        assertTrue(AdminContentController.class.isAnnotationPresent(RequireAdmin.class));
    }

    @Test
    void createTrimsNameAndRejectsDuplicate() {
        when(tagMapper.selectCount(any())).thenReturn(1L);

        BizException error = assertThrows(BizException.class,
                () -> service.create(new TagRequest(" 剪纸 ", 2, true)));

        assertEquals(409, error.getCode());
        verify(tagMapper, never()).insert(any(ArchiveTag.class));
    }

    @Test
    void createRejectsBlankOverlongAndCommaNamesBeforeDatabaseAccess() {
        for (String invalid : List.of("", "   ", "剪".repeat(31), "剪纸,皮影")) {
            BizException error = assertThrows(BizException.class,
                    () -> service.create(new TagRequest(invalid, 0, true)));
            assertEquals(400, error.getCode());
        }
        verify(tagMapper, never()).insert(any(ArchiveTag.class));
    }

    @Test
    void archiveSubmissionRequiresEveryTagToExistAndBeEnabled() {
        when(tagMapper.selectList(any())).thenReturn(List.of());

        BizException error = assertThrows(BizException.class,
                () -> service.requireActive(List.of("剪纸", "木版年画")));

        assertEquals(400, error.getCode());
        assertTrue(error.getMessage().contains("不存在或已停用"));
    }

    @Test
    void renameMigratesOnlyExactCsvTokensInTheSameServiceTransaction() {
        ArchiveTag tag = new ArchiveTag();
        tag.setId(3L);
        tag.setName("剪纸");
        tag.setEnabled(1);
        Archive archive = new Archive();
        archive.setId(8L);
        archive.setTags("剪纸课,剪纸,皮影,剪纸");
        when(tagMapper.selectById(3L)).thenReturn(tag);
        when(archiveMapper.selectList(any())).thenReturn(List.of(archive));

        service.update(3L, new TagRequest(" 剪纸新 ", 2, true));

        assertEquals("剪纸课,剪纸新,皮影,剪纸新", archive.getTags());
        verify(archiveMapper).updateById(archive);
        verify(tagMapper).updateById(tag);
        assertEquals("剪纸新", tag.getName());
    }

    @Test
    void referencedTagDeletionConflictsAndUsesExactCsvBoundaries() {
        ArchiveTag tag = new ArchiveTag();
        tag.setId(3L);
        tag.setName("剪纸");
        when(tagMapper.selectById(3L)).thenReturn(tag);
        when(archiveMapper.selectCount(any())).thenReturn(1L);

        BizException error = assertThrows(BizException.class, () -> service.delete(3L));

        assertEquals(409, error.getCode());
        ArgumentCaptor<LambdaQueryWrapper<Archive>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(archiveMapper).selectCount(captor.capture());
        LambdaQueryWrapper<Archive> query = captor.getValue();
        String sql = query.getSqlSegment();
        assertTrue(sql.contains("tags ="));
        assertEquals(3, sql.split("tags LIKE", -1).length - 1);
        assertTrue(sql.contains("ESCAPE '!'"));
        assertFalse(sql.toUpperCase().contains("FIND_IN_SET"));
        assertTrue(query.getParamNameValuePairs().values().containsAll(
                List.of("剪纸", "剪纸,%", "%,剪纸", "%,剪纸,%")));
        assertFalse(query.getParamNameValuePairs().containsValue("%剪纸%"));
        verify(tagMapper, never()).deleteById(any(Long.class));
    }

    @Test
    void likeWildcardsCannotBroadenCsvBoundaryMatch() {
        LambdaQueryWrapper<Archive> query = new LambdaQueryWrapper<>();

        ArchiveTagService.applyExactCsvMatch(query, "剪_100%!");

        String sql = query.getSqlSegment();
        assertTrue(query.getParamNameValuePairs().values().containsAll(
                List.of("剪_100%!", "剪!_100!%!!,%", "%,剪!_100!%!!", "%,剪!_100!%!!,%")));
        assertTrue(sql.contains("ESCAPE '!'"));
    }
}
