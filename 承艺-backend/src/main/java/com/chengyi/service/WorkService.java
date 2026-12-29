package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chengyi.common.BizException;
import com.chengyi.dto.CreateWorkRequest;
import com.chengyi.dto.PageResult;
import com.chengyi.dto.PublicAuthorVO;
import com.chengyi.dto.WorkVO;
import com.chengyi.entity.Archive;
import com.chengyi.entity.Course;
import com.chengyi.entity.CourseChapter;
import com.chengyi.entity.FileAsset;
import com.chengyi.entity.User;
import com.chengyi.entity.Work;
import com.chengyi.mapper.ArchiveMapper;
import com.chengyi.mapper.CourseChapterMapper;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.mapper.WorkMapper;
import com.chengyi.security.CurrentUser;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class WorkService {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final Set<String> TAGS = Set.of("MASTER_ORIGINAL", "AI_INNOVATION", "LEARNER_PRACTICE");
    private static final Set<String> STATUSES = Set.of(STATUS_PENDING, STATUS_APPROVED, STATUS_REJECTED);

    private final WorkMapper workMapper;
    private final ArchiveMapper archiveMapper;
    private final UserMapper userMapper;
    private final CourseMapper courseMapper;
    private final CourseChapterMapper chapterMapper;
    private final StorageService storageService;
    private final ApplicationEventPublisher eventPublisher;
    private final PointsService pointsService;

    public WorkService(WorkMapper workMapper, ArchiveMapper archiveMapper,
                       UserMapper userMapper, CourseMapper courseMapper,
                       CourseChapterMapper chapterMapper, StorageService storageService,
                       ApplicationEventPublisher eventPublisher, PointsService pointsService) {
        this.workMapper = workMapper;
        this.archiveMapper = archiveMapper;
        this.userMapper = userMapper;
        this.courseMapper = courseMapper;
        this.chapterMapper = chapterMapper;
        this.storageService = storageService;
        this.eventPublisher = eventPublisher;
        this.pointsService = pointsService;
    }

    @Transactional
    public WorkVO create(Long userId, CreateWorkRequest request) {
        User owner = requiredUser(userId);
        FileAsset asset = ownedAsset(request.fileId(), userId);
        validateArchive(request.archiveId());
        validateCourse(request.courseId(), request.chapterId());
        Work work = new Work();
        work.setUserId(userId);
        work.setStatus(STATUS_PENDING);
        work.setLikeCount(0);
        work.setViewCount(0);
        applyRequest(work, request, asset, resolveTag(request.tag(), owner.getRole()));
        workMapper.insert(work);
        return toVOList(List.of(work)).get(0);
    }

    @Transactional
    public WorkVO update(Long id, CurrentUser user, CreateWorkRequest request) {
        Work work = required(id);
        requireOwnerOrAdmin(work, user);
        if (!"ADMIN".equals(user.role()) && STATUS_PENDING.equals(work.getStatus())) {
            throw new BizException(409, "审核中的作品不可编辑");
        }
        FileAsset asset = ownedAsset(request.fileId(), work.getUserId());
        validateArchive(request.archiveId());
        validateCourse(request.courseId(), request.chapterId());
        User owner = requiredUser(work.getUserId());
        String tag = resolveTag(request.tag(), owner.getRole());
        applyRequest(work, request, asset, tag);
        if (!"ADMIN".equals(user.role())) {
            work.setStatus(STATUS_PENDING);
            work.setAuditRemark(null);
            work.setReviewedBy(null);
            work.setReviewedAt(null);
        }
        workMapper.updateById(work);
        return toVOList(List.of(work)).get(0);
    }

    public PageResult<WorkVO> gallery(int page, int size, Long archiveId) {
        return gallery(page, size, archiveId, null, null);
    }

    public PageResult<WorkVO> gallery(int page, int size, Long archiveId, String tag, String keyword) {
        if (tag != null && !tag.isBlank() && !TAGS.contains(tag.trim())) {
            throw new BizException("作品标签不合法");
        }
        Page<Work> result = workMapper.selectPage(new Page<>(Math.max(page, 1), clampSize(size)),
                Wrappers.<Work>lambdaQuery()
                        .eq(Work::getStatus, STATUS_APPROVED)
                        .eq(archiveId != null, Work::getArchiveId, archiveId)
                        .eq(tag != null && !tag.isBlank(), Work::getTag, tag == null ? null : tag.trim())
                        .and(keyword != null && !keyword.isBlank(), w -> w
                                .like(Work::getTitle, keyword.trim()).or()
                                .like(Work::getDescription, keyword.trim()))
                        .orderByDesc(Work::getId));
        return new PageResult<>(toVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    /** 各公开作品标签的实际数量，前端据此隐藏零结果筛选项。 */
    public Map<String, Long> tagCounts() {
        Map<String, Long> counts = new HashMap<>();
        workMapper.selectList(Wrappers.<Work>lambdaQuery()
                        .select(Work::getTag)
                        .eq(Work::getStatus, STATUS_APPROVED))
                .forEach(work -> {
                    if (work.getTag() != null && !work.getTag().isBlank()) {
                        counts.merge(work.getTag(), 1L, Long::sum);
                    }
                });
        return counts;
    }

    /** 公开成长档案使用：只返回该用户已展出的作品。 */
    public PageResult<WorkVO> approvedByOwner(Long userId, int page, int size) {
        Page<Work> result = workMapper.selectPage(new Page<>(Math.max(page, 1), clampSize(size)),
                Wrappers.<Work>lambdaQuery()
                        .eq(Work::getUserId, userId)
                        .eq(Work::getStatus, STATUS_APPROVED)
                        .orderByDesc(Work::getId));
        return new PageResult<>(toVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    public PageResult<WorkVO> mine(Long userId, int page, int size) {
        Page<Work> result = workMapper.selectPage(new Page<>(Math.max(page, 1), clampSize(size)),
                Wrappers.<Work>lambdaQuery().eq(Work::getUserId, userId).orderByDesc(Work::getId));
        return new PageResult<>(toVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    public WorkVO detail(Long id, CurrentUser viewer) {
        Work work = required(id);
        boolean isOwner = viewer != null && viewer.id().equals(work.getUserId());
        boolean isAdmin = viewer != null && "ADMIN".equals(viewer.role());
        if (!STATUS_APPROVED.equals(work.getStatus()) && !isOwner && !isAdmin) {
            throw new BizException(404, "作品不存在或尚未公开");
        }
        if (STATUS_APPROVED.equals(work.getStatus())) {
            workMapper.update(null, Wrappers.<Work>lambdaUpdate()
                    .eq(Work::getId, id).setSql("view_count = view_count + 1"));
            work.setViewCount((work.getViewCount() == null ? 0 : work.getViewCount()) + 1);
        }
        return toVOList(List.of(work)).get(0);
    }

    public PageResult<WorkVO> adminPage(String status, int page, int size) {
        if (status != null && !status.isBlank() && !STATUSES.contains(status.trim())) {
            throw new BizException("作品状态不合法");
        }
        Page<Work> result = workMapper.selectPage(new Page<>(Math.max(page, 1), clampSize(size)),
                Wrappers.<Work>lambdaQuery()
                        .eq(status != null && !status.isBlank(), Work::getStatus,
                                status == null ? null : status.trim())
                        .orderByDesc(Work::getId));
        return new PageResult<>(toVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    @Transactional
    public WorkVO audit(Long workId, Long adminId, boolean approved, String remark) {
        Work work = required(workId);
        if (!STATUS_PENDING.equals(work.getStatus())) {
            throw new BizException(409, "仅待审核作品可执行审核");
        }
        if (!approved && (remark == null || remark.isBlank())) {
            throw new BizException("驳回时必须填写审核意见");
        }
        if (remark != null && remark.length() > 500) {
            throw new BizException("审核意见最多 500 字符");
        }
        work.setStatus(approved ? STATUS_APPROVED : STATUS_REJECTED);
        work.setAuditRemark(remark == null ? null : remark.trim());
        work.setReviewedBy(adminId);
        work.setReviewedAt(LocalDateTime.now());
        workMapper.updateById(work);
        eventPublisher.publishEvent(new UserNotificationEvent(
                work.getUserId(),
                "AUDIT",
                approved ? "作品已通过展出审核" : "作品审核未通过",
                approved ? "你的作品《" + work.getTitle() + "》已在成长展馆展出。"
                        : "你的作品《" + work.getTitle() + "》未通过审核：" + work.getAuditRemark(),
                "WORK",
                workId));
        if (approved) {
            pointsService.addPoints(work.getUserId(), 20, "作品审核通过", "WORK", work.getId());
            pointsService.grantBadge(work.getUserId(), "FIRST_WORK");
        }
        return toVOList(List.of(work)).get(0);
    }

    @Transactional
    public void delete(Long id, CurrentUser user) {
        Work work = required(id);
        requireOwnerOrAdmin(work, user);
        workMapper.deleteById(id);
    }

    private void applyRequest(Work work, CreateWorkRequest request, FileAsset asset, String tag) {
        work.setArchiveId(request.archiveId());
        work.setCourseId(request.courseId());
        work.setChapterId(request.chapterId());
        work.setImageFileId(asset.getId());
        work.setTitle(request.title().trim());
        work.setDescription(trim(request.description()));
        work.setCraftStory(trim(request.craftStory()));
        work.setImageUrl(asset.getUrl());
        work.setCoverUrl(asset.getUrl());
        work.setTag(tag);
    }

    private String resolveTag(String requested, String role) {
        String tag = requested == null || requested.isBlank()
                ? ("MASTER".equals(role) ? "MASTER_ORIGINAL" : "LEARNER_PRACTICE")
                : requested.trim();
        if (!TAGS.contains(tag)) {
            throw new BizException("作品标签不合法");
        }
        if ("MASTER_ORIGINAL".equals(tag) && !Set.of("MASTER", "ADMIN").contains(role)) {
            throw new BizException(403, "仅传承人可发布大师原作");
        }
        return tag;
    }

    private FileAsset ownedAsset(Long fileId, Long ownerId) {
        FileAsset asset = storageService.get(fileId);
        if (!ownerId.equals(asset.getOwnerId())) {
            throw new BizException(403, "只能使用作品作者本人上传的图片");
        }
        return asset;
    }

    private void validateArchive(Long archiveId) {
        if (archiveId == null) return;
        Archive archive = archiveMapper.selectById(archiveId);
        if (archive == null || !ArchiveService.STATUS_PUBLISHED.equals(archive.getStatus())) {
            throw new BizException("只能关联已公开档案");
        }
    }

    /** 章节练习必须挂在已发布课程上，且章节属于该课程。 */
    private void validateCourse(Long courseId, Long chapterId) {
        if (courseId == null) {
            if (chapterId != null) throw new BizException("关联章节时必须选择课程");
            return;
        }
        Course course = courseMapper.selectById(courseId);
        if (course == null || !"PUBLISHED".equals(course.getStatus())) {
            throw new BizException("只能关联已发布课程");
        }
        if (chapterId == null) return;
        CourseChapter chapter = chapterMapper.selectById(chapterId);
        if (chapter == null || !courseId.equals(chapter.getCourseId())) {
            throw new BizException("课程章节不存在");
        }
    }

    private List<WorkVO> toVOList(List<Work> works) {
        if (works.isEmpty()) return List.of();
        Set<Long> archiveIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        Set<Long> courseIds = new HashSet<>();
        Set<Long> chapterIds = new HashSet<>();
        for (Work work : works) {
            if (work.getArchiveId() != null) archiveIds.add(work.getArchiveId());
            if (work.getCourseId() != null) courseIds.add(work.getCourseId());
            if (work.getChapterId() != null) chapterIds.add(work.getChapterId());
            userIds.add(work.getUserId());
        }
        Map<Long, Archive> archives = new HashMap<>();
        if (!archiveIds.isEmpty()) {
            archiveMapper.selectBatchIds(archiveIds).forEach(a -> archives.put(a.getId(), a));
        }
        Map<Long, Course> courses = new HashMap<>();
        if (!courseIds.isEmpty()) {
            courseMapper.selectBatchIds(courseIds).forEach(c -> courses.put(c.getId(), c));
        }
        Map<Long, CourseChapter> chapters = new HashMap<>();
        if (!chapterIds.isEmpty()) {
            chapterMapper.selectBatchIds(chapterIds).forEach(c -> chapters.put(c.getId(), c));
        }
        Map<Long, PublicAuthorVO> authors = new HashMap<>();
        if (!userIds.isEmpty()) {
            userMapper.selectBatchIds(userIds).forEach(u -> authors.put(u.getId(),
                    new PublicAuthorVO(u.getId(), u.getNickname(), u.getAvatarUrl(), u.getBio(), u.getRole())));
        }
        return works.stream().map(work -> {
            Archive archive = archives.get(work.getArchiveId());
            String history = archive != null && ArchiveService.STATUS_PUBLISHED.equals(archive.getStatus())
                    ? archive.getHistory() : null;
            return new WorkVO(work.getId(), work.getUserId(), work.getArchiveId(),
                    archive == null ? null : archive.getName(), history, work.getTitle(), work.getImageUrl(),
                    work.getAiScore(), work.getAiAdvice(), work.getStatus(), work.getAuditRemark(),
                    work.getLikeCount(), work.getViewCount(), work.getCreatedAt(), work.getTag(),
                    work.getDescription(), work.getCraftStory(), work.getCoverUrl(), work.getReviewedAt(),
                    work.getUpdatedAt(), authors.get(work.getUserId()),
                    work.getCourseId(), courses.get(work.getCourseId()) == null ? null : courses.get(work.getCourseId()).getTitle(),
                    work.getChapterId(), chapters.get(work.getChapterId()) == null ? null : chapters.get(work.getChapterId()).getTitle());
        }).toList();
    }

    private Work required(Long id) {
        Work work = workMapper.selectById(id);
        if (work == null) throw new BizException(404, "作品不存在");
        return work;
    }

    private User requiredUser(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) throw new BizException(404, "作者不存在");
        return user;
    }

    private void requireOwnerOrAdmin(Work work, CurrentUser user) {
        if (!"ADMIN".equals(user.role()) && !user.id().equals(work.getUserId())) {
            throw new BizException(403, "只能操作自己的作品");
        }
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private int clampSize(int size) {
        return Math.min(Math.max(size, 1), 50);
    }
}
