package com.chengyi.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.chengyi.common.BizException;
import com.chengyi.dto.CertificateVerificationVO;
import com.chengyi.dto.CourseCertificateVO;
import com.chengyi.entity.Course;
import com.chengyi.entity.CourseChapter;
import com.chengyi.entity.CourseCertificate;
import com.chengyi.entity.LearningProgress;
import com.chengyi.entity.User;
import com.chengyi.mapper.CourseCertificateMapper;
import com.chengyi.mapper.CourseChapterMapper;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.LearningProgressMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.service.impl.CourseCertificateServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourseCertificateServiceTest {
    @Mock private CourseCertificateMapper certificateMapper;
    @Mock private CourseMapper courseMapper;
    @Mock private CourseChapterMapper chapterMapper;
    @Mock private LearningProgressMapper progressMapper;
    @Mock private UserMapper userMapper;
    @InjectMocks private CourseCertificateServiceImpl certificateService;

    @BeforeEach
    void setUp() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, CourseCertificate.class);
        TableInfoHelper.initTableInfo(assistant, CourseChapter.class);
        TableInfoHelper.initTableInfo(assistant, LearningProgress.class);
    }

    @Test
    void incompletePublishedChaptersAreRejectedWithConflict() {
        prepareLearnerWithoutCertificate();
        when(courseMapper.selectById(3L)).thenReturn(course());
        when(chapterMapper.selectList(any())).thenReturn(List.of(chapter(10L), chapter(11L)));
        when(progressMapper.selectList(any())).thenReturn(List.of(completed(10L)));

        BizException error = assertThrows(BizException.class, () -> certificateService.issue(9L, 3L));

        assertEquals(409, error.getCode());
        verify(certificateMapper, never()).insert(any(CourseCertificate.class));
    }

    @Test
    void issueUsesRealCompletionAndStoresNameSnapshots() {
        prepareLearnerWithoutCertificate();
        when(courseMapper.selectById(3L)).thenReturn(course());
        when(chapterMapper.selectList(any())).thenReturn(List.of(chapter(10L), chapter(11L)));
        when(progressMapper.selectList(any())).thenReturn(List.of(completed(10L), completed(11L)));

        CourseCertificateVO result = certificateService.issue(9L, 3L);

        ArgumentCaptor<CourseCertificate> captor = ArgumentCaptor.forClass(CourseCertificate.class);
        verify(certificateMapper).insert(captor.capture());
        CourseCertificate saved = captor.getValue();
        assertTrue(saved.getCertificateNo().matches("CY-[0-9A-F]{32}"));
        assertEquals("剪纸入门", saved.getCourseTitle());
        assertEquals("学习者", saved.getLearnerName());
        assertEquals("VALID", saved.getStatus());
        assertEquals(saved.getIssuedAt(), result.issuedAt());
        assertTrue(result.valid());
    }

    @Test
    void repeatedIssueReturnsOriginalCertificateWithoutRecheckingProgress() {
        User user = learner();
        when(userMapper.lockById(9L)).thenReturn(user);
        CourseCertificate existing = certificate("CY-EXISTING", "VALID");
        when(certificateMapper.selectOne(any())).thenReturn(existing);

        CourseCertificateVO result = certificateService.issue(9L, 3L);

        assertEquals("CY-EXISTING", result.certificateNo());
        assertEquals(existing.getIssuedAt(), result.issuedAt());
        verify(certificateMapper, never()).insert(any(CourseCertificate.class));
        verifyNoInteractions(courseMapper, chapterMapper, progressMapper);
    }

    @Test
    void publicVerificationContainsOnlyDisplaySnapshotAndValidity() {
        CourseCertificate revoked = certificate("CY-REVOKED", "REVOKED");
        when(certificateMapper.selectOne(any())).thenReturn(revoked);

        CertificateVerificationVO result = certificateService.verify("CY-REVOKED");

        assertFalse(result.valid());
        assertEquals("剪纸入门", result.courseTitle());
        assertEquals("学习者", result.learnerName());
        assertEquals(revoked.getIssuedAt().toLocalDate(), result.issuedDate());
        Set<String> fields = java.util.Arrays.stream(CertificateVerificationVO.class.getRecordComponents())
                .map(java.lang.reflect.RecordComponent::getName).collect(java.util.stream.Collectors.toSet());
        assertEquals(Set.of("certificateNo", "courseTitle", "learnerName", "issuedDate", "valid"), fields);
    }

    @Test
    void unknownCertificateIsInvalidWithoutSnapshot() {
        when(certificateMapper.selectOne(any())).thenReturn(null);

        CertificateVerificationVO result = certificateService.verify("CY-UNKNOWN");

        assertFalse(result.valid());
        assertNull(result.courseTitle());
        assertNull(result.learnerName());
        assertNull(result.issuedDate());
    }

    private void prepareLearnerWithoutCertificate() {
        when(userMapper.lockById(9L)).thenReturn(learner());
        when(certificateMapper.selectOne(any())).thenReturn(null);
    }

    private User learner() {
        User user = new User();
        user.setId(9L);
        user.setNickname("学习者");
        user.setPhone("13800000000");
        return user;
    }

    private Course course() {
        Course course = new Course();
        course.setId(3L);
        course.setTitle("剪纸入门");
        course.setStatus("PUBLISHED");
        return course;
    }

    private CourseChapter chapter(Long id) {
        CourseChapter chapter = new CourseChapter();
        chapter.setId(id);
        chapter.setCourseId(3L);
        return chapter;
    }

    private LearningProgress completed(Long chapterId) {
        LearningProgress progress = new LearningProgress();
        progress.setUserId(9L);
        progress.setCourseId(3L);
        progress.setChapterId(chapterId);
        progress.setCompletedAt(LocalDateTime.now().minusDays(1));
        return progress;
    }

    private CourseCertificate certificate(String number, String status) {
        CourseCertificate certificate = new CourseCertificate();
        certificate.setUserId(9L);
        certificate.setCourseId(3L);
        certificate.setCertificateNo(number);
        certificate.setCourseTitle("剪纸入门");
        certificate.setLearnerName("学习者");
        certificate.setIssuedAt(LocalDateTime.of(2026, 11, 28, 10, 30));
        certificate.setStatus(status);
        return certificate;
    }
}
