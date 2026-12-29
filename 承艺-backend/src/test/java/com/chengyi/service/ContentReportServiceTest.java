package com.chengyi.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chengyi.common.BizException;
import com.chengyi.dto.ContentReportVO;
import com.chengyi.dto.CreateContentReportRequest;
import com.chengyi.dto.HandleContentReportRequest;
import com.chengyi.entity.ContentReport;
import com.chengyi.entity.Post;
import com.chengyi.entity.Work;
import com.chengyi.mapper.ArchiveMapper;
import com.chengyi.mapper.ContentReportMapper;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.PostMapper;
import com.chengyi.mapper.WorkMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ContentReportServiceTest {

    @Mock private ContentReportMapper reportMapper;
    @Mock private ArchiveMapper archiveMapper;
    @Mock private WorkMapper workMapper;
    @Mock private CourseMapper courseMapper;
    @Mock private PostMapper postMapper;
    @Mock private ApplicationEventPublisher eventPublisher;
    @InjectMocks private ContentReportService reportService;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), ContentReport.class);
    }

    @Test
    void createRejectsMissingTarget() {
        when(archiveMapper.selectById(10L)).thenReturn(null);

        BizException error = assertThrows(BizException.class,
                () -> reportService.create(9L, request("ARCHIVE", 10L)));

        assertEquals(404, error.getCode());
        verify(reportMapper, never()).insert(any(ContentReport.class));
    }

    @Test
    void createRejectsExistingPendingReport() {
        when(workMapper.selectById(10L)).thenReturn(new Work());
        when(reportMapper.selectCount(any())).thenReturn(1L);

        BizException error = assertThrows(BizException.class,
                () -> reportService.create(9L, request("WORK", 10L)));

        assertEquals(409, error.getCode());
        verify(reportMapper, never()).insert(any(ContentReport.class));
    }

    @Test
    void createMapsConcurrentPendingUniqueConflict() {
        when(postMapper.selectById(10L)).thenReturn(new Post());
        when(reportMapper.selectCount(any())).thenReturn(0L);
        doThrow(new DuplicateKeyException("uk_content_report_pending"))
                .when(reportMapper).insert(any(ContentReport.class));

        BizException error = assertThrows(BizException.class,
                () -> reportService.create(9L, request("POST", 10L)));

        assertEquals(409, error.getCode());
    }

    @Test
    void createStoresPendingGuardWithoutChangingTarget() {
        when(postMapper.selectById(10L)).thenReturn(new Post());
        when(reportMapper.selectCount(any())).thenReturn(0L);

        reportService.create(9L, request(" post ", 10L));

        ArgumentCaptor<ContentReport> captor = ArgumentCaptor.forClass(ContentReport.class);
        verify(reportMapper).insert(captor.capture());
        ContentReport saved = captor.getValue();
        assertEquals("POST", saved.getTargetType());
        assertEquals(ContentReportService.STATUS_PENDING, saved.getStatus());
        assertEquals(9L, saved.getPendingReporterId());
        verify(postMapper).selectById(10L);
        verify(postMapper, never()).updateById(any(Post.class));
    }

    @Test
    void handleRejectsAlreadyProcessedReport() {
        ContentReport report = pendingReport();
        report.setStatus(ContentReportService.STATUS_RESOLVED);
        when(reportMapper.selectById(1L)).thenReturn(report);

        BizException error = assertThrows(BizException.class, () -> reportService.handle(
                1L, 99L, new HandleContentReportRequest("REJECTED", "重复处理")));

        assertEquals(409, error.getCode());
        verify(reportMapper, never()).update(any(), any());
    }

    @Test
    void handleResolvesAtomicallyAndClearsPendingGuard() {
        ContentReport report = pendingReport();
        when(reportMapper.selectById(1L)).thenReturn(report);
        when(reportMapper.update(isNull(), any())).thenReturn(1);

        ContentReportVO result = reportService.handle(
                1L, 99L, new HandleContentReportRequest(" resolved ", " 已核实并处理 "));

        assertEquals(ContentReportService.STATUS_RESOLVED, result.status());
        assertEquals("已核实并处理", result.handleRemark());
        assertEquals(99L, result.handledBy());
        assertNull(report.getPendingReporterId());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Wrapper<ContentReport>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(reportMapper).update(isNull(), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("id"));
        assertTrue(sql.contains("status"));

        ArgumentCaptor<UserNotificationEvent> eventCaptor = ArgumentCaptor.forClass(UserNotificationEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        UserNotificationEvent event = eventCaptor.getValue();
        assertEquals(9L, event.userId());
        assertEquals(NotificationService.TYPE_REPORT, event.type());
        assertEquals("REPORT", event.targetType());
        assertEquals(1L, event.targetId());
        assertTrue(event.content().contains("已核实并处理"));
    }

    @Test
    void handleSkipsNotificationWhenAdminHandlesOwnReport() {
        ContentReport report = pendingReport();
        report.setReporterId(99L);
        report.setPendingReporterId(99L);
        when(reportMapper.selectById(1L)).thenReturn(report);
        when(reportMapper.update(isNull(), any())).thenReturn(1);

        reportService.handle(1L, 99L, new HandleContentReportRequest("RESOLVED", "已处理"));

        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void adminPageAppliesAllRequestedFilters() {
        when(reportMapper.selectPage(any(), any())).thenReturn(new Page<ContentReport>(1, 20));

        reportService.adminPage(" pending ", " work ", 10L, 1, 20);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Wrapper<ContentReport>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(reportMapper).selectPage(any(), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("status"));
        assertTrue(sql.contains("target_type"));
        assertTrue(sql.contains("target_id"));
    }

    private CreateContentReportRequest request(String targetType, Long targetId) {
        return new CreateContentReportRequest(targetType, targetId, "不良内容", "具体描述");
    }

    private ContentReport pendingReport() {
        ContentReport report = new ContentReport();
        report.setId(1L);
        report.setReporterId(9L);
        report.setTargetType("WORK");
        report.setTargetId(10L);
        report.setReason("不良内容");
        report.setStatus(ContentReportService.STATUS_PENDING);
        report.setPendingReporterId(9L);
        return report;
    }
}
