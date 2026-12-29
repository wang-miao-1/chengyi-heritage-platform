package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.dto.AuditRequest;
import com.chengyi.dto.CourseVO;
import com.chengyi.dto.MasterCardVO;
import com.chengyi.dto.MasterProfileVO;
import com.chengyi.dto.PracticeVO;
import com.chengyi.dto.PublicAuthorVO;
import com.chengyi.dto.ReviewPracticeRequest;
import com.chengyi.dto.SubmitPracticeRequest;
import com.chengyi.dto.WorkVO;
import com.chengyi.entity.Archive;
import com.chengyi.entity.Course;
import com.chengyi.entity.CourseChapter;
import com.chengyi.entity.MasterApplication;
import com.chengyi.entity.MasterPractice;
import com.chengyi.entity.User;
import com.chengyi.entity.Work;
import com.chengyi.mapper.ArchiveMapper;
import com.chengyi.mapper.CourseChapterMapper;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.MasterApplicationMapper;
import com.chengyi.mapper.MasterPracticeMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.mapper.WorkMapper;
import com.chengyi.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class MasterService {
    private final MasterApplicationMapper applicationMapper;
    private final MasterPracticeMapper practiceMapper;
    private final UserMapper userMapper;
    private final WorkMapper workMapper;
    private final CourseMapper courseMapper;
    private final CourseChapterMapper chapterMapper;
    private final ArchiveMapper archiveMapper;
    private final WorkService workService;
    private final StorageService storageService;

    public MasterService(MasterApplicationMapper applicationMapper,
                         MasterPracticeMapper practiceMapper,
                         UserMapper userMapper,
                         WorkMapper workMapper,
                         CourseMapper courseMapper,
                         CourseChapterMapper chapterMapper,
                         ArchiveMapper archiveMapper,
                         WorkService workService,
                         StorageService storageService) {
        this.applicationMapper = applicationMapper;
        this.practiceMapper = practiceMapper;
        this.userMapper = userMapper;
        this.workMapper = workMapper;
        this.courseMapper = courseMapper;
        this.chapterMapper = chapterMapper;
        this.archiveMapper = archiveMapper;
        this.workService = workService;
        this.storageService = storageService;
    }

    public record PracticeImage(byte[] bytes, String mime) {
    }

    public List<MasterCardVO> listApprovedMasters() {
        List<MasterApplication> applications = applicationMapper.selectList(
                Wrappers.<MasterApplication>lambdaQuery()
                        .eq(MasterApplication::getStatus, MasterApplicationService.STATUS_APPROVED)
                        .orderByDesc(MasterApplication::getId));
        Map<Long, MasterApplication> latest = new LinkedHashMap<>();
        for (MasterApplication application : applications) {
            latest.putIfAbsent(application.getUserId(), application);
        }
        if (latest.isEmpty()) {
            return List.of();
        }
        Map<Long, User> users = userMapper.selectBatchIds(latest.keySet()).stream()
                .filter(user -> "MASTER".equals(user.getRole()) && "ACTIVE".equals(user.getStatus()))
                .collect(Collectors.toMap(User::getId, Function.identity()));
        return latest.values().stream()
                .filter(application -> users.containsKey(application.getUserId()))
                .map(application -> toCard(application, users.get(application.getUserId())))
                .toList();
    }

    public MasterProfileVO profile(Long masterUserId) {
        MasterApplication application = approvedApplication(masterUserId);
        User master = activeMaster(masterUserId);
        List<Work> works = workMapper.selectList(Wrappers.<Work>lambdaQuery()
                .eq(Work::getUserId, masterUserId)
                .eq(Work::getStatus, WorkService.STATUS_APPROVED)
                .orderByDesc(Work::getId)
                .last("LIMIT 12"));
        List<Course> courses = courseMapper.selectList(Wrappers.<Course>lambdaQuery()
                .eq(Course::getTeacherId, masterUserId)
                .eq(Course::getStatus, "PUBLISHED")
                .orderByDesc(Course::getId)
                .last("LIMIT 50"));
        return new MasterProfileVO(masterUserId, application.getRealName(), master.getNickname(),
                master.getAvatarUrl(), application.getCraftType(), application.getBio(),
                toWorkVOs(works), toCourseVOs(courses, master));
    }

    public List<CourseVO> workbenchCourses(CurrentUser currentUser) {
        requireWorkbenchRole(currentUser);
        User teacher = requireUser(currentUser.id());
        List<Course> courses = courseMapper.selectList(Wrappers.<Course>lambdaQuery()
                .eq(Course::getTeacherId, currentUser.id())
                .orderByDesc(Course::getId));
        return toCourseVOs(courses, teacher);
    }

    @Transactional
    public PracticeVO submitPractice(Long studentUserId, SubmitPracticeRequest request) {
        if (request.courseId() == null && request.masterUserId() == null) {
            throw new BizException(400, "请选择关联课程或负责传承人");
        }
        Work work = workMapper.selectById(request.workId());
        if (work == null) {
            throw new BizException(404, "练习作品不存在");
        }
        if (!studentUserId.equals(work.getUserId())) {
            throw new BizException(403, "只能提交自己的练习作品");
        }
        if (practiceMapper.selectCount(Wrappers.<MasterPractice>lambdaQuery()
                .eq(MasterPractice::getWorkId, work.getId())) > 0) {
            throw new BizException(409, "该作品已提交人工点评");
        }

        Long masterUserId = request.masterUserId();
        if (request.courseId() != null) {
            Course course = courseMapper.selectById(request.courseId());
            if (course == null || !"PUBLISHED".equals(course.getStatus()) || course.getTeacherId() == null) {
                throw new BizException(404, "可提交的课程不存在");
            }
            if (masterUserId != null && !masterUserId.equals(course.getTeacherId())) {
                throw new BizException(400, "负责传承人与课程教师不一致");
            }
            masterUserId = course.getTeacherId();
        }
        approvedApplication(masterUserId);
        activeMaster(masterUserId);

        MasterPractice practice = new MasterPractice();
        practice.setWorkId(work.getId());
        practice.setStudentUserId(studentUserId);
        practice.setCourseId(request.courseId());
        practice.setAssignedMasterId(masterUserId);
        practiceMapper.insert(practice);
        return toPracticeVOs(List.of(practice)).get(0);
    }

    public List<PracticeVO> workbenchPractices(CurrentUser currentUser) {
        if (!"MASTER".equals(currentUser.role())) {
            throw new BizException(403, "仅传承人可进行人工点评");
        }
        Map<Long, MasterPractice> practices = new LinkedHashMap<>();
        practiceMapper.selectList(Wrappers.<MasterPractice>lambdaQuery()
                        .eq(MasterPractice::getAssignedMasterId, currentUser.id()))
                .forEach(practice -> practices.put(practice.getId(), practice));
        List<Long> courseIds = courseMapper.selectList(Wrappers.<Course>lambdaQuery()
                        .eq(Course::getTeacherId, currentUser.id()))
                .stream().map(Course::getId).toList();
        if (!courseIds.isEmpty()) {
            practiceMapper.selectList(Wrappers.<MasterPractice>lambdaQuery()
                            .in(MasterPractice::getCourseId, courseIds))
                    .forEach(practice -> practices.put(practice.getId(), practice));
        }
        return toPracticeVOs(practices.values().stream()
                .sorted(Comparator.comparing(MasterPractice::getId).reversed()).toList());
    }

    public List<PracticeVO> allPractices() {
        return toPracticeVOs(practiceMapper.selectList(Wrappers.<MasterPractice>lambdaQuery()
                .orderByDesc(MasterPractice::getId)));
    }

    @Transactional
    public PracticeVO reviewPractice(Long practiceId, CurrentUser currentUser, ReviewPracticeRequest request) {
        if (!"MASTER".equals(currentUser.role())) {
            throw new BizException(403, "仅传承人可进行人工点评");
        }
        MasterPractice practice = requirePractice(practiceId);
        boolean assigned = currentUser.id().equals(practice.getAssignedMasterId());
        boolean courseOwner = false;
        if (practice.getCourseId() != null) {
            Course course = courseMapper.selectById(practice.getCourseId());
            courseOwner = course != null && currentUser.id().equals(course.getTeacherId());
        }
        if (!assigned && !courseOwner) {
            throw new BizException(403, "只能点评分配给自己或自己课程关联的练习");
        }
        practice.setScore(request.score());
        practice.setReviewComment(request.comment().trim());
        practice.setReviewedBy(currentUser.id());
        practice.setReviewedAt(LocalDateTime.now());
        practiceMapper.updateById(practice);
        return toPracticeVOs(List.of(practice)).get(0);
    }

    public PracticeImage practiceImage(Long practiceId, CurrentUser currentUser) {
        MasterPractice practice = requirePractice(practiceId);
        boolean isStudent = currentUser.id().equals(practice.getStudentUserId());
        boolean isAdmin = "ADMIN".equals(currentUser.role());
        boolean isAssignedMaster = "MASTER".equals(currentUser.role())
                && currentUser.id().equals(practice.getAssignedMasterId());
        boolean isCourseOwner = false;
        if ("MASTER".equals(currentUser.role()) && practice.getCourseId() != null) {
            Course course = courseMapper.selectById(practice.getCourseId());
            isCourseOwner = course != null && currentUser.id().equals(course.getTeacherId());
        }
        if (!isStudent && !isAdmin && !isAssignedMaster && !isCourseOwner) {
            throw new BizException(403, "无权查看该练习图片");
        }
        Work work = workMapper.selectById(practice.getWorkId());
        if (work == null) {
            throw new BizException(404, "练习作品不存在");
        }
        var asset = storageService.get(work.getImageFileId());
        return new PracticeImage(storageService.read(asset), asset.getMime());
    }

    @Transactional
    public PracticeVO assignPractice(Long practiceId, Long masterUserId) {
        MasterPractice practice = requirePractice(practiceId);
        approvedApplication(masterUserId);
        activeMaster(masterUserId);
        practice.setAssignedMasterId(masterUserId);
        practice.setReviewedBy(null);
        practice.setReviewedAt(null);
        practice.setScore(null);
        practice.setReviewComment(null);
        practiceMapper.update(null, Wrappers.<MasterPractice>lambdaUpdate()
                .eq(MasterPractice::getId, practiceId)
                .set(MasterPractice::getAssignedMasterId, masterUserId)
                .set(MasterPractice::getReviewedBy, null)
                .set(MasterPractice::getReviewedAt, null)
                .set(MasterPractice::getScore, null)
                .set(MasterPractice::getReviewComment, null));
        return toPracticeVOs(List.of(practice)).get(0);
    }

    @Transactional
    public PracticeVO auditPractice(Long practiceId, Long adminId, AuditRequest request) {
        MasterPractice practice = requirePractice(practiceId);
        workService.audit(practice.getWorkId(), adminId, request.approved(), request.remark());
        return toPracticeVOs(List.of(practice)).get(0);
    }

    public MasterApplication approvedApplication(Long masterUserId) {
        MasterApplication application = applicationMapper.selectOne(Wrappers.<MasterApplication>lambdaQuery()
                .eq(MasterApplication::getUserId, masterUserId)
                .eq(MasterApplication::getStatus, MasterApplicationService.STATUS_APPROVED)
                .orderByDesc(MasterApplication::getId)
                .last("LIMIT 1"));
        if (application == null) {
            throw new BizException(404, "传承人不存在或尚未通过审核");
        }
        return application;
    }

    private MasterPractice requirePractice(Long practiceId) {
        MasterPractice practice = practiceMapper.selectById(practiceId);
        if (practice == null) {
            throw new BizException(404, "练习记录不存在");
        }
        return practice;
    }

    private User activeMaster(Long masterUserId) {
        User master = userMapper.selectById(masterUserId);
        if (master == null || !"MASTER".equals(master.getRole()) || !"ACTIVE".equals(master.getStatus())) {
            throw new BizException(404, "传承人不存在或已停用");
        }
        return master;
    }

    private void requireWorkbenchRole(CurrentUser currentUser) {
        if (!"MASTER".equals(currentUser.role()) && !"ADMIN".equals(currentUser.role())) {
            throw new BizException(403, "仅传承人或管理员可进入工作台");
        }
    }

    private User requireUser(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(404, "用户不存在");
        }
        return user;
    }

    private MasterCardVO toCard(MasterApplication application, User user) {
        return new MasterCardVO(user.getId(), application.getRealName(), user.getNickname(),
                user.getAvatarUrl(), application.getCraftType(), application.getBio());
    }

    private List<WorkVO> toWorkVOs(List<Work> works) {
        Set<Long> archiveIds = works.stream().map(Work::getArchiveId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Archive> archives = archiveIds.isEmpty() ? Map.of() : archiveMapper.selectBatchIds(archiveIds)
                .stream().collect(Collectors.toMap(Archive::getId, Function.identity()));
        Set<Long> userIds = works.stream().map(Work::getUserId).collect(Collectors.toSet());
        Map<Long, PublicAuthorVO> authors = userIds.isEmpty() ? Map.of() : userMapper.selectBatchIds(userIds)
                .stream().collect(Collectors.toMap(User::getId, user -> new PublicAuthorVO(user.getId(),
                        user.getNickname(), user.getAvatarUrl(), user.getBio(), user.getRole())));
        return works.stream().map(work -> {
            Archive archive = archives.get(work.getArchiveId());
            return new WorkVO(work.getId(), work.getUserId(), work.getArchiveId(),
                    archive == null ? null : archive.getName(), archive == null ? null : archive.getHistory(),
                    work.getTitle(), work.getImageUrl(), work.getAiScore(), work.getAiAdvice(), work.getStatus(),
                    work.getAuditRemark(), work.getLikeCount(), work.getViewCount(), work.getCreatedAt(),
                    work.getTag(), work.getDescription(), work.getCraftStory(), work.getCoverUrl(),
                    work.getReviewedAt(), work.getUpdatedAt(), authors.get(work.getUserId()),
                    work.getCourseId(), null, work.getChapterId(), null);
        }).toList();
    }

    private List<CourseVO> toCourseVOs(List<Course> courses, User teacher) {
        if (courses.isEmpty()) {
            return List.of();
        }
        Map<Long, Long> chapterCounts = chapterMapper.selectList(Wrappers.<CourseChapter>lambdaQuery()
                        .in(CourseChapter::getCourseId, courses.stream().map(Course::getId).toList()))
                .stream().collect(Collectors.groupingBy(CourseChapter::getCourseId, Collectors.counting()));
        return courses.stream().map(course -> new CourseVO(course.getId(), course.getTitle(), course.getIntro(),
                course.getCoverUrl(), course.getCraftType(), course.getTeacherId(), teacher.getNickname(),
                course.getDifficulty(), course.getStatus(), course.getViewCount(), course.getLikeCount(),
                chapterCounts.getOrDefault(course.getId(), 0L).intValue(), course.getCreatedAt())).toList();
    }

    private List<PracticeVO> toPracticeVOs(List<MasterPractice> practices) {
        if (practices.isEmpty()) {
            return List.of();
        }
        Map<Long, Work> works = workMapper.selectBatchIds(practices.stream().map(MasterPractice::getWorkId).toList())
                .stream().collect(Collectors.toMap(Work::getId, Function.identity()));
        List<Long> courseIds = practices.stream().map(MasterPractice::getCourseId)
                .filter(Objects::nonNull).distinct().toList();
        Map<Long, Course> courses = courseIds.isEmpty() ? Map.of() : courseMapper.selectBatchIds(courseIds)
                .stream().collect(Collectors.toMap(Course::getId, Function.identity()));
        Set<Long> userIds = practices.stream().flatMap(practice -> java.util.stream.Stream.of(
                        practice.getStudentUserId(), practice.getAssignedMasterId(), practice.getReviewedBy()))
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> userNames = userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getNickname));

        List<PracticeVO> result = new ArrayList<>();
        for (MasterPractice practice : practices) {
            Work work = works.get(practice.getWorkId());
            Course course = practice.getCourseId() == null ? null : courses.get(practice.getCourseId());
            result.add(new PracticeVO(practice.getId(), practice.getWorkId(),
                    work == null ? null : work.getTitle(), work == null ? null : work.getImageUrl(),
                    work == null ? null : work.getStatus(), practice.getStudentUserId(),
                    userNames.get(practice.getStudentUserId()), practice.getCourseId(),
                    course == null ? null : course.getTitle(), practice.getAssignedMasterId(),
                    userNames.get(practice.getAssignedMasterId()), practice.getScore(),
                    practice.getReviewComment(), practice.getReviewedBy(), userNames.get(practice.getReviewedBy()),
                    practice.getReviewedAt(), practice.getCreatedAt()));
        }
        return result;
    }
}
