package com.chengyi.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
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
import com.chengyi.service.CourseCertificateService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class CourseCertificateServiceImpl implements CourseCertificateService {
    private static final String VALID = "VALID";

    private final CourseCertificateMapper certificateMapper;
    private final CourseMapper courseMapper;
    private final CourseChapterMapper chapterMapper;
    private final LearningProgressMapper progressMapper;
    private final UserMapper userMapper;

    public CourseCertificateServiceImpl(CourseCertificateMapper certificateMapper, CourseMapper courseMapper,
                                        CourseChapterMapper chapterMapper, LearningProgressMapper progressMapper,
                                        UserMapper userMapper) {
        this.certificateMapper = certificateMapper;
        this.courseMapper = courseMapper;
        this.chapterMapper = chapterMapper;
        this.progressMapper = progressMapper;
        this.userMapper = userMapper;
    }

    @Override
    @Transactional
    public CourseCertificateVO issue(Long userId, Long courseId) {
        User user = userMapper.lockById(userId);
        if (user == null) {
            throw new BizException(401, "登录状态无效，请重新登录");
        }
        CourseCertificate existing = findByUserAndCourse(userId, courseId);
        if (existing != null) {
            return toVO(existing);
        }

        Course course = requireCompletedCourse(userId, courseId);
        CourseCertificate certificate = new CourseCertificate();
        certificate.setUserId(userId);
        certificate.setCourseId(courseId);
        certificate.setCertificateNo(newCertificateNo());
        certificate.setCourseTitle(course.getTitle());
        certificate.setLearnerName(user.getNickname() == null || user.getNickname().isBlank()
                ? "承艺学员" : user.getNickname().trim());
        certificate.setIssuedAt(LocalDateTime.now());
        certificate.setStatus(VALID);
        certificateMapper.insert(certificate);
        return toVO(certificate);
    }

    @Override
    public List<CourseCertificateVO> myCertificates(Long userId) {
        return certificateMapper.selectList(Wrappers.<CourseCertificate>lambdaQuery()
                        .eq(CourseCertificate::getUserId, userId)
                        .orderByDesc(CourseCertificate::getIssuedAt)
                        .orderByDesc(CourseCertificate::getId)).stream()
                .map(this::toVO).toList();
    }

    @Override
    public CertificateVerificationVO verify(String certificateNo) {
        String normalizedNo = certificateNo == null ? "" : certificateNo.trim();
        CourseCertificate certificate = certificateMapper.selectOne(Wrappers.<CourseCertificate>lambdaQuery()
                .eq(CourseCertificate::getCertificateNo, normalizedNo)
                .last("LIMIT 1"));
        if (certificate == null) {
            return new CertificateVerificationVO(normalizedNo, null, null, null, false);
        }
        return new CertificateVerificationVO(certificate.getCertificateNo(), certificate.getCourseTitle(),
                certificate.getLearnerName(), certificate.getIssuedAt().toLocalDate(), VALID.equals(certificate.getStatus()));
    }

    private Course requireCompletedCourse(Long userId, Long courseId) {
        Course course = courseMapper.selectById(courseId);
        if (course == null || !"PUBLISHED".equals(course.getStatus())) {
            throw new BizException(404, "课程不存在");
        }
        List<CourseChapter> chapters = chapterMapper.selectList(Wrappers.<CourseChapter>lambdaQuery()
                .eq(CourseChapter::getCourseId, courseId)
                .orderByAsc(CourseChapter::getSeq)
                .orderByAsc(CourseChapter::getId));
        if (chapters.isEmpty()) {
            throw new BizException(409, "课程尚无已发布章节，不能签发结业证书");
        }
        Set<Long> completedChapterIds = progressMapper.selectList(Wrappers.<LearningProgress>lambdaQuery()
                        .eq(LearningProgress::getUserId, userId)
                        .eq(LearningProgress::getCourseId, courseId)
                        .isNotNull(LearningProgress::getCompletedAt)).stream()
                .map(LearningProgress::getChapterId).collect(Collectors.toSet());
        boolean completed = chapters.stream().allMatch(chapter -> completedChapterIds.contains(chapter.getId()));
        if (!completed) {
            throw new BizException(409, "完成课程全部已发布章节后才能生成结业证书");
        }
        return course;
    }

    private CourseCertificate findByUserAndCourse(Long userId, Long courseId) {
        return certificateMapper.selectOne(Wrappers.<CourseCertificate>lambdaQuery()
                .eq(CourseCertificate::getUserId, userId)
                .eq(CourseCertificate::getCourseId, courseId)
                .last("LIMIT 1"));
    }

    private String newCertificateNo() {
        return "CY-" + UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT);
    }

    private CourseCertificateVO toVO(CourseCertificate certificate) {
        return new CourseCertificateVO(certificate.getCertificateNo(), certificate.getCourseId(),
                certificate.getCourseTitle(), certificate.getLearnerName(), certificate.getIssuedAt(),
                VALID.equals(certificate.getStatus()));
    }
}
