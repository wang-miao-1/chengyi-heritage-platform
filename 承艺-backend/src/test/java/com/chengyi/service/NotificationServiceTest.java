package com.chengyi.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.chengyi.common.BizException;
import com.chengyi.dto.NotificationUnreadCountVO;
import com.chengyi.entity.Notification;
import com.chengyi.entity.User;
import com.chengyi.mapper.NotificationMapper;
import com.chengyi.mapper.UserMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock private NotificationMapper notificationMapper;
    @Mock private UserMapper userMapper;
    @InjectMocks private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), Notification.class);
    }

    @Test
    void sendRejectsMissingRecipient() {
        when(userMapper.selectById(9L)).thenReturn(null);

        BizException error = assertThrows(BizException.class, () -> notificationService.send(
                9L, NotificationService.TYPE_SYSTEM, "标题", "内容", null, null));

        assertEquals(404, error.getCode());
        verify(notificationMapper, never()).insert(any(Notification.class));
    }

    @Test
    void sendNormalizesTypeAndPersistsBusinessTarget() {
        User recipient = new User();
        recipient.setId(9L);
        when(userMapper.selectById(9L)).thenReturn(recipient);

        Notification result = notificationService.send(
                9L, " audit ", " 审核结果 ", " 已通过 ", " work ", 12L);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationMapper).insert(captor.capture());
        Notification saved = captor.getValue();
        assertEquals("AUDIT", saved.getType());
        assertEquals("审核结果", saved.getTitle());
        assertEquals("WORK", saved.getTargetType());
        assertEquals(12L, saved.getTargetId());
        assertNull(saved.getReadAt());
        assertNotNull(saved.getCreatedAt());
        assertEquals(saved, result);
    }

    @Test
    void markReadRejectsAnotherUsersNotification() {
        Notification notification = notification(11L, 2L);
        when(notificationMapper.selectById(11L)).thenReturn(notification);

        BizException error = assertThrows(BizException.class,
                () -> notificationService.markRead(9L, 11L));

        assertEquals(404, error.getCode());
        verify(notificationMapper, never()).update(any(), any());
    }

    @Test
    void markReadKeepsOwnerAndUnreadConditionsInUpdate() {
        when(notificationMapper.selectById(11L)).thenReturn(notification(11L, 9L));

        notificationService.markRead(9L, 11L);

        Wrapper<Notification> wrapper = captureUpdateWrapper();
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("id"));
        assertTrue(sql.contains("user_id"));
        assertTrue(sql.contains("read_at"));
    }

    @Test
    void unreadCountAndMarkAllAreScopedToCurrentUser() {
        when(notificationMapper.selectCount(any())).thenReturn(3L);
        NotificationUnreadCountVO count = notificationService.unreadCount(9L);
        assertEquals(3L, count.unreadCount());

        notificationService.markAllRead(9L);
        Wrapper<Notification> wrapper = captureUpdateWrapper();
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("user_id"));
        assertTrue(sql.contains("read_at"));
    }

    private Wrapper<Notification> captureUpdateWrapper() {
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Wrapper<Notification>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(notificationMapper).update(isNull(), captor.capture());
        return captor.getValue();
    }

    private Notification notification(Long id, Long userId) {
        Notification notification = new Notification();
        notification.setId(id);
        notification.setUserId(userId);
        notification.setType(NotificationService.TYPE_SYSTEM);
        notification.setTitle("标题");
        notification.setContent("内容");
        return notification;
    }
}
