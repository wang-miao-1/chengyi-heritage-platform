package com.chengyi.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chengyi.common.BizException;
import com.chengyi.dto.ContentAppealVO;
import com.chengyi.dto.CreateContentAppealRequest;
import com.chengyi.dto.HandleContentAppealRequest;
import com.chengyi.entity.Archive;
import com.chengyi.entity.ContentAppeal;
import com.chengyi.entity.Course;
import com.chengyi.entity.User;
import com.chengyi.entity.Work;
import com.chengyi.mapper.ArchiveMapper;
import com.chengyi.mapper.ContentAppealMapper;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.mapper.WorkMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
class ContentAppealServiceTest {

    @Mock private ContentAppealMapper appealMapper;
    @Mock private ArchiveMapper archiveMapper;
    @Mock private WorkMapper workMapper;
    @Mock private CourseMapper courseMapper;
    @Mock private UserMapper userMapper;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Spy private ObjectMapper objectMapper = new ObjectMapper();
    @InjectMocks private ContentAppealService appealService;

    @BeforeEach
    void setUp() {
        initTableInfo(ContentAppeal.class);
        initTableInfo(Work.class);
        initTableInfo(Archive.class);
        initTableInfo(Course.class);
    }

    @Test
    void createRejectsNonOwner() {
        when(workMapper.selectById(10L)).thenReturn(work(8L, "REJECTED"));

        BizException error = assertThrows(BizException.class,
                () -> appealService.create(9L, request("WORK", 10L)));

        assertEquals(403, error.getCode());
        verify(appealMapper, never()).insert(any(ContentAppeal.class));
    }

    @Test
    void createRejectsNonRejectedTarget() {
        when(workMapper.selectById(10L)).thenReturn(work(9L, "APPROVED"));

        BizException error = assertThrows(BizException.class,
                () -> appealService.create(9L, request("WORK", 10L)));

        assertEquals(409, error.getCode());
        verify(appealMapper, never()).insert(any(ContentAppeal.class));
    }

    @Test
    void createRejectsExistingPendingAppeal() {
        when(workMapper.selectById(10L)).thenReturn(work(9L, "REJECTED"));
        when(appealMapper.selectCount(any())).thenReturn(1L);

        BizException error = assertThrows(BizException.class,
                () -> appealService.create(9L, request("WORK", 10L)));

        assertEquals(409, error.getCode());
        verify(appealMapper, never()).insert(any(ContentAppeal.class));
    }

    @Test
    void createMapsConcurrentPendingUniqueConflict() {
        when(workMapper.selectById(10L)).thenReturn(work(9L, "REJECTED"));
        when(appealMapper.selectCount(any())).thenReturn(0L);
        doThrow(new DuplicateKeyException("uk_content_appeal_pending"))
                .when(appealMapper).insert(any(ContentAppeal.class));

        BizException error = assertThrows(BizException.class,
                () -> appealService.create(9L, request("WORK", 10L)));

        assertEquals(409, error.getCode());
    }

    @Test
    void createStoresPendingGuardAndEvidenceWithoutChangingTarget() {
        Work work = work(9L, "REJECTED");
        when(workMapper.selectById(10L)).thenReturn(work);
        when(workMapper.selectBatchIds(any())).thenReturn(List.of(work));
        when(appealMapper.selectCount(any())).thenReturn(0L);

        ContentAppealVO result = appealService.create(9L, request(" work ", 10L));

        ArgumentCaptor<ContentAppeal> captor = ArgumentCaptor.forClass(ContentAppeal.class);
        verify(appealMapper).insert(captor.capture());
        ContentAppeal saved = captor.getValue();
        assertEquals("WORK", saved.getTargetType());
        assertEquals(ContentAppealService.STATUS_PENDING, saved.getStatus());
        assertEquals(9L, saved.getPendingAppellantId());
        assertEquals("作品存在误判", saved.getReason());
        assertTrue(saved.getEvidenceUrls().contains("https://example.com/proof.png"));
        assertEquals(List.of("https://example.com/proof.png", "/uploads/proof.png"), result.evidenceUrls());
        assertEquals("测试作品", result.targetTitle());
        assertEquals("REJECTED", result.currentTargetStatus());
        verify(workMapper, never()).update(any(), any());
    }

    @Test
    void createSupportsArchiveOwner() {
        Archive archive = archive(9L, "REJECTED");
        when(archiveMapper.selectById(10L)).thenReturn(archive);
        when(appealMapper.selectCount(any())).thenReturn(0L);

        appealService.create(9L, request("ARCHIVE", 10L));

        ArgumentCaptor<ContentAppeal> captor = ArgumentCaptor.forClass(ContentAppeal.class);
        verify(appealMapper).insert(captor.capture());
        assertEquals("ARCHIVE", captor.getValue().getTargetType());
        assertEquals(9L, captor.getValue().getAppellantId());
    }

    @Test
    void createSupportsCourseOwner() {
        Course course = course(9L, "REJECTED");
        when(courseMapper.selectById(10L)).thenReturn(course);
        when(appealMapper.selectCount(any())).thenReturn(0L);

        appealService.create(9L, request("COURSE", 10L));

        ArgumentCaptor<ContentAppeal> captor = ArgumentCaptor.forClass(ContentAppeal.class);
        verify(appealMapper).insert(captor.capture());
        assertEquals("COURSE", captor.getValue().getTargetType());
        assertEquals(9L, captor.getValue().getAppellantId());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "//evil.example/proof", "javascript:alert(1)", "relative/proof.png",
            "https://user@example.com/proof", "https:///missing-host", "/bad path/proof.png"
    })
    void createRejectsUnsafeEvidenceUrls(String url) {
        CreateContentAppealRequest request = new CreateContentAppealRequest(
                "WORK", 10L, "作品存在误判", List.of(url));

        BizException error = assertThrows(BizException.class, () -> appealService.create(9L, request));

        assertEquals(400, error.getCode());
        verify(appealMapper, never()).insert(any(ContentAppeal.class));
    }

    @Test
    void handleRejectsAlreadyProcessedAppeal() {
        ContentAppeal appeal = pendingAppeal("WORK");
        appeal.setStatus(ContentAppealService.STATUS_ACCEPTED);
        when(appealMapper.selectById(1L)).thenReturn(appeal);

        BizException error = assertThrows(BizException.class, () -> appealService.handle(
                1L, 99L, new HandleContentAppealRequest("REJECTED", "重复处理")));

        assertEquals(409, error.getCode());
        verify(appealMapper, never()).update(any(), any());
    }

    @Test
    void handleRejectsConcurrentAppealUpdate() {
        when(appealMapper.selectById(1L)).thenReturn(pendingAppeal("WORK"));
        when(appealMapper.update(isNull(), any())).thenReturn(0);

        BizException error = assertThrows(BizException.class, () -> appealService.handle(
                1L, 99L, new HandleContentAppealRequest("ACCEPTED", "同意复审")));

        assertEquals(409, error.getCode());
        verify(workMapper, never()).update(any(), any());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void handleAcceptRestoresWorkToPendingAndPublishesNotification() {
        ContentAppeal appeal = pendingAppeal("WORK");
        Work pendingWork = work(9L, "PENDING");
        when(appealMapper.selectById(1L)).thenReturn(appeal);
        when(appealMapper.update(isNull(), any())).thenReturn(1);
        when(workMapper.update(isNull(), any())).thenReturn(1);
        when(workMapper.selectBatchIds(any())).thenReturn(List.of(pendingWork));
        when(userMapper.selectBatchIds(any())).thenReturn(List.of(user(9L, "申诉人"), user(99L, "管理员")));

        ContentAppealVO result = appealService.handle(
                1L, 99L, new HandleContentAppealRequest(" accepted ", " 同意重新审核 "));

        assertEquals(ContentAppealService.STATUS_ACCEPTED, result.status());
        assertEquals("PENDING", result.currentTargetStatus());
        assertFalse("APPROVED".equals(result.currentTargetStatus()));
        assertEquals("同意重新审核", result.handleRemark());
        assertEquals(99L, result.handledBy());
        assertEquals("申诉人", result.appellantNickname());
        assertEquals("管理员", result.handlerNickname());
        assertNull(appeal.getPendingAppellantId());

        ArgumentCaptor<LambdaUpdateWrapper<Work>> workUpdate = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(workMapper).update(isNull(), workUpdate.capture());
        assertTrue(workUpdate.getValue().getSqlSegment().contains("status"));
        assertTrue(workUpdate.getValue().getParamNameValuePairs().containsValue("REJECTED"));
        assertTrue(workUpdate.getValue().getParamNameValuePairs().containsValue("PENDING"));
        assertFalse(workUpdate.getValue().getParamNameValuePairs().containsValue("APPROVED"));
        assertTrue(workUpdate.getValue().getSqlSet().contains("audit_remark"));
        assertTrue(workUpdate.getValue().getSqlSet().contains("reviewed_by"));
        assertTrue(workUpdate.getValue().getSqlSet().contains("reviewed_at"));

        ArgumentCaptor<UserNotificationEvent> eventCaptor = ArgumentCaptor.forClass(UserNotificationEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        UserNotificationEvent event = eventCaptor.getValue();
        assertEquals(9L, event.userId());
        assertEquals(NotificationService.TYPE_APPEAL, event.type());
        assertEquals("APPEAL", event.targetType());
        assertEquals(1L, event.targetId());
        assertTrue(event.content().contains("重新进入审核"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void handleAcceptRestoresArchiveAndClearsReviewFields() {
        when(appealMapper.selectById(1L)).thenReturn(pendingAppeal("ARCHIVE"));
        when(appealMapper.update(isNull(), any())).thenReturn(1);
        when(archiveMapper.update(isNull(), any())).thenReturn(1);

        appealService.handle(1L, 99L, new HandleContentAppealRequest("ACCEPTED", "同意复审"));

        ArgumentCaptor<LambdaUpdateWrapper<Archive>> update = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(archiveMapper).update(isNull(), update.capture());
        assertTrue(update.getValue().getParamNameValuePairs().containsValue("PENDING"));
        assertTrue(update.getValue().getSqlSet().contains("review_remark"));
        assertTrue(update.getValue().getSqlSet().contains("reviewed_by"));
        assertTrue(update.getValue().getSqlSet().contains("reviewed_at"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void handleAcceptRestoresCourseToPending() {
        when(appealMapper.selectById(1L)).thenReturn(pendingAppeal("COURSE"));
        when(appealMapper.update(isNull(), any())).thenReturn(1);
        when(courseMapper.update(isNull(), any())).thenReturn(1);

        appealService.handle(1L, 99L, new HandleContentAppealRequest("ACCEPTED", "同意复审"));

        ArgumentCaptor<LambdaUpdateWrapper<Course>> update = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(courseMapper).update(isNull(), update.capture());
        assertTrue(update.getValue().getSqlSegment().contains("status"));
        assertTrue(update.getValue().getParamNameValuePairs().containsValue("REJECTED"));
        assertTrue(update.getValue().getParamNameValuePairs().containsValue("PENDING"));
        assertFalse(update.getValue().getParamNameValuePairs().containsValue("PUBLISHED"));
    }

    @Test
    void handleAcceptRejectsTargetStateRace() {
        when(appealMapper.selectById(1L)).thenReturn(pendingAppeal("WORK"));
        when(appealMapper.update(isNull(), any())).thenReturn(1);
        when(workMapper.update(isNull(), any())).thenReturn(0);

        BizException error = assertThrows(BizException.class, () -> appealService.handle(
                1L, 99L, new HandleContentAppealRequest("ACCEPTED", "同意复审")));

        assertEquals(409, error.getCode());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void handleRejectKeepsTargetRejected() {
        ContentAppeal appeal = pendingAppeal("WORK");
        when(appealMapper.selectById(1L)).thenReturn(appeal);
        when(appealMapper.update(isNull(), any())).thenReturn(1);
        when(workMapper.selectBatchIds(any())).thenReturn(List.of(work(9L, "REJECTED")));

        ContentAppealVO result = appealService.handle(
                1L, 99L, new HandleContentAppealRequest("REJECTED", "申诉依据不足"));

        assertEquals(ContentAppealService.STATUS_REJECTED, result.status());
        assertEquals("REJECTED", result.currentTargetStatus());
        verify(workMapper, never()).update(any(), any());
        verify(archiveMapper, never()).update(any(), any());
        verify(courseMapper, never()).update(any(), any());
    }

    @Test
    void handleSkipsNotificationWhenAdminHandlesOwnAppeal() {
        ContentAppeal appeal = pendingAppeal("WORK");
        appeal.setAppellantId(99L);
        appeal.setPendingAppellantId(99L);
        when(appealMapper.selectById(1L)).thenReturn(appeal);
        when(appealMapper.update(isNull(), any())).thenReturn(1);

        appealService.handle(1L, 99L, new HandleContentAppealRequest("REJECTED", "已复核"));

        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void mineScopesQueryToCurrentAppellant() {
        when(appealMapper.selectPage(any(), any())).thenReturn(new Page<ContentAppeal>(1, 20));

        appealService.mine(9L, 1, 20);

        ArgumentCaptor<LambdaQueryWrapper<ContentAppeal>> query = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(appealMapper).selectPage(any(), query.capture());
        assertTrue(query.getValue().getSqlSegment().contains("appellant_id"));
        assertTrue(query.getValue().getParamNameValuePairs().containsValue(9L));
        assertFalse(query.getValue().getParamNameValuePairs().containsValue(8L));
    }

    @Test
    @SuppressWarnings("unchecked")
    void adminPageAppliesRequestedFilters() {
        when(appealMapper.selectPage(any(), any())).thenReturn(new Page<ContentAppeal>(1, 20));

        appealService.adminPage(" pending ", " work ", 10L, 1, 20);

        ArgumentCaptor<LambdaQueryWrapper<ContentAppeal>> query = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(appealMapper).selectPage(any(), query.capture());
        assertTrue(query.getValue().getSqlSegment().contains("status"));
        assertTrue(query.getValue().getSqlSegment().contains("target_type"));
        assertTrue(query.getValue().getSqlSegment().contains("target_id"));
        assertTrue(query.getValue().getParamNameValuePairs().values().containsAll(
                List.of("PENDING", "WORK", 10L)));
    }

    private CreateContentAppealRequest request(String targetType, Long targetId) {
        return new CreateContentAppealRequest(targetType, targetId, " 作品存在误判 ",
                List.of("https://example.com/proof.png", "/uploads/proof.png"));
    }

    private ContentAppeal pendingAppeal(String targetType) {
        ContentAppeal appeal = new ContentAppeal();
        appeal.setId(1L);
        appeal.setAppellantId(9L);
        appeal.setTargetType(targetType);
        appeal.setTargetId(10L);
        appeal.setReason("作品存在误判");
        appeal.setEvidenceUrls("[\"/uploads/proof.png\"]");
        appeal.setStatus(ContentAppealService.STATUS_PENDING);
        appeal.setPendingAppellantId(9L);
        appeal.setCreatedAt(LocalDateTime.now());
        return appeal;
    }

    private Work work(Long ownerId, String status) {
        Work work = new Work();
        work.setId(10L);
        work.setUserId(ownerId);
        work.setTitle("测试作品");
        work.setStatus(status);
        return work;
    }

    private Archive archive(Long ownerId, String status) {
        Archive archive = new Archive();
        archive.setId(10L);
        archive.setCreatedBy(ownerId);
        archive.setName("测试档案");
        archive.setStatus(status);
        return archive;
    }

    private Course course(Long ownerId, String status) {
        Course course = new Course();
        course.setId(10L);
        course.setTeacherId(ownerId);
        course.setTitle("测试课程");
        course.setStatus(status);
        return course;
    }

    private User user(Long id, String nickname) {
        User user = new User();
        user.setId(id);
        user.setNickname(nickname);
        user.setAvatarUrl("/avatar/" + id + ".png");
        return user;
    }

    private void initTableInfo(Class<?> type) {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), type);
    }
}
