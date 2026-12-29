package com.chengyi.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chengyi.common.BizException;
import com.chengyi.dto.ChapterRequest;
import com.chengyi.dto.CourseChapterVO;
import com.chengyi.dto.CourseDetailVO;
import com.chengyi.dto.CourseLearningVO;
import com.chengyi.dto.CourseVO;
import com.chengyi.dto.CreateCourseRequest;
import com.chengyi.dto.LearningDashboardVO;
import com.chengyi.dto.LearningProgressVO;
import com.chengyi.dto.PageResult;
import com.chengyi.dto.TeacherVO;
import com.chengyi.entity.Course;
import com.chengyi.entity.CourseChapter;
import com.chengyi.entity.LearningNote;
import com.chengyi.entity.LearningProgress;
import com.chengyi.entity.PracticeSubmission;
import com.chengyi.entity.User;
import com.chengyi.mapper.CourseChapterMapper;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.LearningNoteMapper;
import com.chengyi.mapper.LearningProgressMapper;
import com.chengyi.mapper.PracticeSubmissionMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.security.CurrentUser;
import com.chengyi.service.CourseService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CourseServiceImpl implements CourseService {

    private static final String STATUS_PUBLISHED = "PUBLISHED";
    private static final Set<String> DIFFICULTIES = Set.of("BEGINNER", "INTERMEDIATE", "ADVANCED");

    private final CourseMapper courseMapper;
    private final CourseChapterMapper chapterMapper;
    private final LearningProgressMapper progressMapper;
    private final LearningNoteMapper noteMapper;
    private final PracticeSubmissionMapper practiceMapper;
    private final UserMapper userMapper;

    public CourseServiceImpl(CourseMapper courseMapper,
                             CourseChapterMapper chapterMapper,
                             LearningProgressMapper progressMapper,
                             LearningNoteMapper noteMapper,
                             PracticeSubmissionMapper practiceMapper,
                             UserMapper userMapper) {
        this.courseMapper = courseMapper;
        this.chapterMapper = chapterMapper;
        this.progressMapper = progressMapper;
        this.noteMapper = noteMapper;
        this.practiceMapper = practiceMapper;
        this.userMapper = userMapper;
    }

    @Override
    public PageResult<CourseVO> page(int page, int size, String craftType, String difficulty) {
        Page<Course> pager = new Page<>(Math.max(page, 1), clampSize(size));
        Page<Course> result = courseMapper.selectPage(pager, Wrappers.<Course>lambdaQuery()
                .eq(Course::getStatus, STATUS_PUBLISHED)
                .eq(hasText(craftType), Course::getCraftType, craftType)
                .eq(hasText(difficulty), Course::getDifficulty, difficulty)
                .orderByDesc(Course::getId));
        return new PageResult<>(toVOList(result.getRecords()), result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public Map<String, Map<String, Long>> facets() {
        List<Course> courses = courseMapper.selectList(Wrappers.<Course>lambdaQuery()
                .select(Course::getCraftType, Course::getDifficulty)
                .eq(Course::getStatus, STATUS_PUBLISHED));
        Map<String, Long> crafts = courses.stream()
                .filter(course -> hasText(course.getCraftType()))
                .collect(Collectors.groupingBy(Course::getCraftType, Collectors.counting()));
        Map<String, Long> difficulties = courses.stream()
                .filter(course -> hasText(course.getDifficulty()))
                .collect(Collectors.groupingBy(Course::getDifficulty, Collectors.counting()));
        return Map.of("crafts", crafts, "difficulties", difficulties);
    }

    @Override
    public PageResult<CourseVO> managePage(int page, int size, String craftType, String difficulty, CurrentUser user) {
        requireTeacher(user);
        Page<Course> pager = new Page<>(Math.max(page, 1), clampSize(size));
        Page<Course> result = courseMapper.selectPage(pager, Wrappers.<Course>lambdaQuery()
                .eq(!isAdmin(user), Course::getTeacherId, user.id())
                .eq(hasText(craftType), Course::getCraftType, craftType)
                .eq(hasText(difficulty), Course::getDifficulty, difficulty)
                .orderByDesc(Course::getUpdatedAt)
                .orderByDesc(Course::getId));
        return new PageResult<>(toVOList(result.getRecords()), result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public CourseDetailVO detail(Long id, CurrentUser user) {
        Course course = requireCourse(id);
        if (!STATUS_PUBLISHED.equals(course.getStatus()) && !canManage(user, course)) {
            throw new BizException(404, "课程不存在");
        }
        if (STATUS_PUBLISHED.equals(course.getStatus())) {
            courseMapper.update(null, Wrappers.<Course>lambdaUpdate()
                    .eq(Course::getId, id)
                    .setSql("view_count = view_count + 1"));
            course.setViewCount((course.getViewCount() == null ? 0 : course.getViewCount()) + 1);
        }

        List<CourseChapter> chapters = chapterMapper.selectList(Wrappers.<CourseChapter>lambdaQuery()
                .eq(CourseChapter::getCourseId, id)
                .orderByAsc(CourseChapter::getSeq)
                .orderByAsc(CourseChapter::getId));
        List<CourseChapterVO> chapterVOs = chapters.stream()
                .map(c -> new CourseChapterVO(c.getId(), c.getCourseId(), c.getTitle(), c.getVideoUrl(),
                        c.getDuration(), c.getContent(), c.getSeq()))
                .toList();

        List<LearningProgressVO> progressList = List.of();
        LearningProgressVO current = null;
        if (user != null) {
            List<LearningProgress> records = progressMapper.selectList(Wrappers.<LearningProgress>lambdaQuery()
                    .eq(LearningProgress::getUserId, user.id())
                    .eq(LearningProgress::getCourseId, id));
            progressList = records.stream().map(this::toProgressVO).toList();
            current = records.stream()
                    .max(Comparator.comparing(this::progressTime, Comparator.nullsFirst(Comparator.naturalOrder())))
                    .map(this::toProgressVO)
                    .orElse(null);
        }

        User teacher = course.getTeacherId() == null ? null : userMapper.selectById(course.getTeacherId());
        TeacherVO teacherVO = teacher == null ? null
                : new TeacherVO(teacher.getId(), teacher.getNickname(), teacher.getAvatarUrl(), teacher.getBio());
        CourseVO courseVO = toVO(course, teacher == null ? null : teacher.getNickname(), chapters.size());
        return new CourseDetailVO(courseVO, teacherVO, chapterVOs, current, progressList);
    }

    @Override
    @Transactional
    public CourseVO create(CreateCourseRequest request, CurrentUser user) {
        requireTeacher(user);
        validateCourse(request);
        Course course = new Course();
        applyRequest(course, request);
        course.setTeacherId(user.id());
        course.setStatus("DRAFT");
        course.setViewCount(0);
        course.setLikeCount(0);
        courseMapper.insert(course);
        return toVO(course, teacherName(user.id()), 0);
    }

    @Override
    @Transactional
    public CourseVO update(Long courseId, CreateCourseRequest request, CurrentUser user) {
        Course course = requireManagedCourse(courseId, user);
        validateCourse(request);
        applyRequest(course, request);
        courseMapper.updateById(course);
        return toVO(course, teacherName(course.getTeacherId()), chapterCount(courseId));
    }

    @Override
    @Transactional
    public CourseVO publish(Long courseId, CurrentUser user) {
        Course course = requireManagedCourse(courseId, user);
        if (chapterCount(courseId) == 0) {
            throw new BizException(400, "至少添加一个章节后才能发布课程");
        }
        course.setStatus(STATUS_PUBLISHED);
        courseMapper.updateById(course);
        return toVO(course, teacherName(course.getTeacherId()), chapterCount(courseId));
    }

    @Override
    @Transactional
    public void delete(Long courseId, CurrentUser user) {
        Course course = requireManagedCourse(courseId, user);
        courseMapper.deleteById(course.getId());
    }

    @Override
    @Transactional
    public CourseVO publishChapter(Long courseId, ChapterRequest request, CurrentUser user) {
        Course course = requireManagedCourse(courseId, user);
        validateChapter(request);
        CourseChapter chapter = new CourseChapter();
        chapter.setCourseId(courseId);
        applyChapter(chapter, request);
        chapterMapper.insert(chapter);
        if (!STATUS_PUBLISHED.equals(course.getStatus())) {
            course.setStatus(STATUS_PUBLISHED);
            courseMapper.updateById(course);
        }
        return toVO(course, teacherName(course.getTeacherId()), chapterCount(courseId));
    }

    @Override
    @Transactional
    public CourseVO updateChapter(Long courseId, Long chapterId, ChapterRequest request, CurrentUser user) {
        Course course = requireManagedCourse(courseId, user);
        CourseChapter chapter = requireChapter(courseId, chapterId);
        validateChapter(request);
        applyChapter(chapter, request);
        chapterMapper.updateById(chapter);
        return toVO(course, teacherName(course.getTeacherId()), chapterCount(courseId));
    }

    @Override
    @Transactional
    public void deleteChapter(Long courseId, Long chapterId, CurrentUser user) {
        requireManagedCourse(courseId, user);
        CourseChapter chapter = requireChapter(courseId, chapterId);
        progressMapper.delete(Wrappers.<LearningProgress>lambdaQuery().eq(LearningProgress::getChapterId, chapterId));
        noteMapper.delete(Wrappers.<LearningNote>lambdaQuery().eq(LearningNote::getChapterId, chapterId));
        practiceMapper.delete(Wrappers.<PracticeSubmission>lambdaQuery().eq(PracticeSubmission::getChapterId, chapterId));
        chapterMapper.deleteById(chapter.getId());
    }

    @Override
    @Transactional
    public LearningProgressVO markProgress(Long userId, Long courseId, Long chapterId, Integer position) {
        requirePublishedCourse(courseId);
        requireChapter(courseId, chapterId);
        LearningProgress progress = findProgress(userId, courseId, chapterId);
        if (progress == null) {
            progress = new LearningProgress();
            progress.setUserId(userId);
            progress.setCourseId(courseId);
            progress.setChapterId(chapterId);
            progress.setLastPosition(position == null ? 0 : position);
            progress.setUpdatedAt(LocalDateTime.now());
            progressMapper.insert(progress);
        } else {
            // position 为空表示只记录「看过本章」，不改写已有的播放位置，避免续播点被清零
            if (position != null) {
                progress.setLastPosition(position);
            }
            progress.setUpdatedAt(LocalDateTime.now());
            progressMapper.updateById(progress);
        }
        return toProgressVO(progress);
    }

    @Override
    @Transactional
    public LearningProgressVO markComplete(Long userId, Long courseId, Long chapterId) {
        requirePublishedCourse(courseId);
        requireChapter(courseId, chapterId);
        LearningProgress progress = findProgress(userId, courseId, chapterId);
        if (progress == null) {
            progress = new LearningProgress();
            progress.setUserId(userId);
            progress.setCourseId(courseId);
            progress.setChapterId(chapterId);
            progress.setLastPosition(0);
        }
        progress.setCompletedAt(progress.getCompletedAt() == null ? LocalDateTime.now() : progress.getCompletedAt());
        progress.setUpdatedAt(LocalDateTime.now());
        if (progress.getId() == null) {
            progressMapper.insert(progress);
        } else {
            progressMapper.updateById(progress);
        }
        return toProgressVO(progress);
    }

    @Override
    public LearningDashboardVO dashboard(Long userId) {
        List<LearningProgress> allProgress = progressMapper.selectList(Wrappers.<LearningProgress>lambdaQuery()
                .eq(LearningProgress::getUserId, userId)
                .orderByDesc(LearningProgress::getUpdatedAt));
        if (allProgress.isEmpty()) {
            return new LearningDashboardVO(0, 0, 0, List.of());
        }
        List<Long> courseIds = allProgress.stream().map(LearningProgress::getCourseId).distinct().toList();
        Map<Long, Course> courses = courseMapper.selectBatchIds(courseIds).stream()
                .collect(Collectors.toMap(Course::getId, Function.identity()));
        List<CourseChapter> chapters = chapterMapper.selectList(Wrappers.<CourseChapter>lambdaQuery()
                .in(CourseChapter::getCourseId, courseIds));
        Map<Long, Long> totals = chapters.stream()
                .collect(Collectors.groupingBy(CourseChapter::getCourseId, Collectors.counting()));
        Map<Long, CourseVO> courseVOs = toVOList(courses.values().stream().toList()).stream()
                .collect(Collectors.toMap(CourseVO::id, Function.identity()));

        int completedCourses = 0;
        List<CourseLearningVO> items = new java.util.ArrayList<>();
        for (Long courseId : courseIds) {
            CourseVO course = courseVOs.get(courseId);
            if (course == null) {
                continue;
            }
            List<LearningProgress> records = allProgress.stream()
                    .filter(p -> courseId.equals(p.getCourseId())).toList();
            LearningProgress latest = records.get(0);
            int completed = (int) records.stream().filter(p -> p.getCompletedAt() != null).count();
            int total = totals.getOrDefault(courseId, 0L).intValue();
            if (total > 0 && completed >= total) {
                completedCourses++;
            }
            items.add(new CourseLearningVO(course, latest.getChapterId(), completed, total,
                    latest.getLastPosition(), progressTime(latest)));
        }
        int completedChapters = items.stream().mapToInt(CourseLearningVO::completedChapters).sum();
        return new LearningDashboardVO(items.size(), completedCourses, completedChapters, items);
    }

    private void validateCourse(CreateCourseRequest request) {
        if (!DIFFICULTIES.contains(request.difficulty())) {
            throw new BizException(400, "课程难度不合法");
        }
    }

    private void validateChapter(ChapterRequest request) {
        if (request.duration() != null && request.duration() < 0) {
            throw new BizException(400, "章节时长不能小于 0");
        }
    }

    private void applyRequest(Course course, CreateCourseRequest request) {
        course.setTitle(request.title().trim());
        course.setIntro(request.intro());
        course.setCoverUrl(request.coverUrl());
        course.setCraftType(request.craftType().trim());
        course.setDifficulty(request.difficulty());
    }

    private void applyChapter(CourseChapter chapter, ChapterRequest request) {
        chapter.setTitle(request.title().trim());
        chapter.setVideoUrl(request.videoUrl());
        chapter.setDuration(request.duration());
        chapter.setContent(request.content());
        chapter.setSeq(request.seq() == null ? 0 : request.seq());
    }

    private Course requireManagedCourse(Long courseId, CurrentUser user) {
        requireTeacher(user);
        Course course = requireCourse(courseId);
        if (!canManage(user, course)) {
            throw new BizException(403, "只能操作自己创建的课程");
        }
        return course;
    }

    private Course requireCourse(Long courseId) {
        Course course = courseMapper.selectById(courseId);
        if (course == null) {
            throw new BizException(404, "课程不存在");
        }
        return course;
    }

    private void requirePublishedCourse(Long courseId) {
        Course course = requireCourse(courseId);
        if (!STATUS_PUBLISHED.equals(course.getStatus())) {
            throw new BizException(404, "课程不存在");
        }
    }

    private CourseChapter requireChapter(Long courseId, Long chapterId) {
        CourseChapter chapter = chapterId == null ? null : chapterMapper.selectById(chapterId);
        if (chapter == null || !courseId.equals(chapter.getCourseId())) {
            throw new BizException(404, "章节不存在");
        }
        return chapter;
    }

    private LearningProgress findProgress(Long userId, Long courseId, Long chapterId) {
        return progressMapper.selectOne(Wrappers.<LearningProgress>lambdaQuery()
                .eq(LearningProgress::getUserId, userId)
                .eq(LearningProgress::getCourseId, courseId)
                .eq(LearningProgress::getChapterId, chapterId)
                .last("LIMIT 1"));
    }

    private LearningProgressVO toProgressVO(LearningProgress progress) {
        return new LearningProgressVO(progress.getCourseId(), progress.getChapterId(), progress.getLastPosition(),
                progress.getCompletedAt() != null, progressTime(progress));
    }

    private LocalDateTime progressTime(LearningProgress progress) {
        return progress.getUpdatedAt() != null ? progress.getUpdatedAt() : progress.getCreatedAt();
    }

    private void requireTeacher(CurrentUser user) {
        if (user == null || !(isAdmin(user) || "MASTER".equals(user.role()))) {
            throw new BizException(403, "需要传承人或管理员权限");
        }
    }

    private boolean canManage(CurrentUser user, Course course) {
        return user != null && (isAdmin(user)
                || ("MASTER".equals(user.role()) && Objects.equals(user.id(), course.getTeacherId())));
    }

    private boolean isAdmin(CurrentUser user) {
        return user != null && "ADMIN".equals(user.role());
    }

    private int chapterCount(Long courseId) {
        return Math.toIntExact(chapterMapper.selectCount(Wrappers.<CourseChapter>lambdaQuery()
                .eq(CourseChapter::getCourseId, courseId)));
    }

    private List<CourseVO> toVOList(Collection<Course> input) {
        List<Course> courses = input.stream().toList();
        if (courses.isEmpty()) {
            return List.of();
        }
        Set<Long> teacherIds = courses.stream().map(Course::getTeacherId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> teacherNames = new HashMap<>();
        if (!teacherIds.isEmpty()) {
            for (User user : userMapper.selectBatchIds(teacherIds)) {
                teacherNames.put(user.getId(), user.getNickname());
            }
        }
        List<Long> courseIds = courses.stream().map(Course::getId).toList();
        Map<Long, Long> counts = chapterMapper.selectList(Wrappers.<CourseChapter>lambdaQuery()
                        .in(CourseChapter::getCourseId, courseIds)).stream()
                .collect(Collectors.groupingBy(CourseChapter::getCourseId, Collectors.counting()));
        return courses.stream().map(course -> toVO(course, teacherNames.get(course.getTeacherId()),
                counts.getOrDefault(course.getId(), 0L).intValue())).toList();
    }

    private CourseVO toVO(Course course, String teacherName, int chapterCount) {
        return new CourseVO(course.getId(), course.getTitle(), course.getIntro(), course.getCoverUrl(),
                course.getCraftType(), course.getTeacherId(), teacherName, course.getDifficulty(), course.getStatus(),
                course.getViewCount(), course.getLikeCount(), chapterCount, course.getCreatedAt());
    }

    private String teacherName(Long teacherId) {
        if (teacherId == null) {
            return null;
        }
        User user = userMapper.selectById(teacherId);
        return user == null ? null : user.getNickname();
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private int clampSize(int size) {
        return Math.min(Math.max(size, 1), 50);
    }
}
