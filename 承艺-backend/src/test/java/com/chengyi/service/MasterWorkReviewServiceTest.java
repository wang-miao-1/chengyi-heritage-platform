package com.chengyi.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.chengyi.common.BizException;
import com.chengyi.dto.MasterWorkReviewRequest;
import com.chengyi.dto.MasterWorkReviewVO;
import com.chengyi.entity.MasterWorkReview;
import com.chengyi.entity.User;
import com.chengyi.entity.Work;
import com.chengyi.mapper.MasterWorkReviewMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.mapper.WorkMapper;
import com.chengyi.security.CurrentUser;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MasterWorkReviewServiceTest {
    @Mock private MasterWorkReviewMapper reviewMapper;
    @Mock private WorkMapper workMapper;
    @Mock private UserMapper userMapper;
    @Mock private ApplicationEventPublisher eventPublisher;
    @InjectMocks private MasterWorkReviewService service;

    @BeforeEach
    void setUp() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, MasterWorkReview.class);
        TableInfoHelper.initTableInfo(assistant, Work.class);
    }

    @Test
    void onlyMasterCanSubmitReview() {
        BizException error = assertThrows(BizException.class, () -> service.upsert(
                new CurrentUser(7L, "LEARNER"), 1L, request()));
        assertEquals(403, error.getCode());
        verifyNoInteractions(workMapper, reviewMapper, userMapper);
    }

    @Test
    void updateChangesOnlyCurrentMastersOwnReview() {
        Work work = work(1L, WorkService.STATUS_APPROVED);
        MasterWorkReview existing = new MasterWorkReview();
        existing.setId(9L);
        existing.setWorkId(1L);
        existing.setMasterUserId(7L);
        User master = new User();
        master.setId(7L);
        master.setNickname("传承人");
        when(workMapper.selectById(1L)).thenReturn(work);
        when(reviewMapper.selectOne(any())).thenReturn(existing);
        when(workMapper.selectBatchIds(any())).thenReturn(List.of(work));
        when(userMapper.selectBatchIds(any())).thenReturn(List.of(master));

        MasterWorkReviewVO result = service.upsert(new CurrentUser(7L, "MASTER"), 1L, request());

        assertEquals(85, result.totalScore());
        assertEquals(7L, result.masterUserId());
        verify(reviewMapper).updateById(existing);
        verify(reviewMapper, never()).insert(any(MasterWorkReview.class));
        verify(workMapper, never()).updateById(any(Work.class));
        verify(eventPublisher).publishEvent(any(UserNotificationEvent.class));
    }

    @Test
    void publicReviewsHidePendingWork() {
        when(workMapper.selectById(1L)).thenReturn(work(1L, WorkService.STATUS_PENDING));
        BizException error = assertThrows(BizException.class, () -> service.publicReviews(1L));
        assertEquals(404, error.getCode());
        verify(reviewMapper, never()).selectList(any());
    }

    private MasterWorkReviewRequest request() {
        return new MasterWorkReviewRequest(80, 90, 85, 85, "技法稳定，文化表达清晰");
    }

    private Work work(Long id, String status) {
        Work work = new Work();
        work.setId(id);
        work.setUserId(3L);
        work.setTitle("剪纸练习");
        work.setImageUrl("/works/1.jpg");
        work.setStatus(status);
        return work;
    }
}
