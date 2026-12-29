package com.chengyi.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.dto.LearningPathDetailVO;
import com.chengyi.dto.LearningPathNodeRequest;
import com.chengyi.dto.LearningPathNodeVO;
import com.chengyi.dto.LearningPathRequest;
import com.chengyi.dto.LearningPathSummaryVO;
import com.chengyi.entity.Course;
import com.chengyi.entity.CourseChapter;
import com.chengyi.entity.LearningPath;
import com.chengyi.entity.LearningPathNode;
import com.chengyi.entity.LearningProgress;
import com.chengyi.mapper.CourseChapterMapper;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.LearningPathMapper;
import com.chengyi.mapper.LearningPathNodeMapper;
import com.chengyi.mapper.LearningProgressMapper;
import com.chengyi.security.CurrentUser;
import com.chengyi.service.LearningPathService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class LearningPathServiceImpl implements LearningPathService {
    private final LearningPathMapper pathMapper;
    private final LearningPathNodeMapper nodeMapper;
    private final CourseMapper courseMapper;
    private final CourseChapterMapper chapterMapper;
    private final LearningProgressMapper progressMapper;

    public LearningPathServiceImpl(LearningPathMapper pathMapper, LearningPathNodeMapper nodeMapper,
                                   CourseMapper courseMapper, CourseChapterMapper chapterMapper,
                                   LearningProgressMapper progressMapper) {
        this.pathMapper = pathMapper;
        this.nodeMapper = nodeMapper;
        this.courseMapper = courseMapper;
        this.chapterMapper = chapterMapper;
        this.progressMapper = progressMapper;
    }

    @Override
    public List<LearningPathSummaryVO> list() {
        List<LearningPath> paths = pathMapper.selectList(Wrappers.<LearningPath>lambdaQuery().orderByDesc(LearningPath::getId));
        if (paths.isEmpty()) {
            return List.of();
        }
        List<Long> ids = paths.stream().map(LearningPath::getId).toList();
        Map<Long, Long> counts = nodeMapper.selectList(Wrappers.<LearningPathNode>lambdaQuery()
                        .in(LearningPathNode::getPathId, ids)).stream()
                .collect(Collectors.groupingBy(LearningPathNode::getPathId, Collectors.counting()));
        return paths.stream().map(path -> new LearningPathSummaryVO(path.getId(), path.getTitle(),
                path.getDescription(), counts.getOrDefault(path.getId(), 0L).intValue())).toList();
    }

    @Override
    public LearningPathDetailVO detail(Long pathId, CurrentUser user) {
        LearningPath path = requirePath(pathId);
        boolean manager = canManagePath(user, path);
        List<LearningPathNode> nodes = nodeMapper.selectList(Wrappers.<LearningPathNode>lambdaQuery()
                .eq(LearningPathNode::getPathId, pathId)
                .orderByAsc(LearningPathNode::getSeq)
                .orderByAsc(LearningPathNode::getId));
        List<Long> courseIds = nodes.stream().map(LearningPathNode::getCourseId).distinct().toList();
        Map<Long, Course> courses = courseIds.isEmpty() ? Map.of() : courseMapper.selectBatchIds(courseIds).stream()
                .collect(Collectors.toMap(Course::getId, Function.identity()));
        if (!manager) {
            nodes = nodes.stream().filter(node -> {
                Course course = courses.get(node.getCourseId());
                return course != null && "PUBLISHED".equals(course.getStatus());
            }).toList();
        }

        Map<Long, Boolean> courseCompletion = completion(user == null ? null : user.id(), courseIds);
        Map<Long, Boolean> nodeCompletion = new HashMap<>();
        List<LearningPathNodeVO> result = nodes.stream().map(node -> {
            Course course = courses.get(node.getCourseId());
            boolean completed = courseCompletion.getOrDefault(node.getCourseId(), false);
            nodeCompletion.put(node.getId(), completed);
            return new LearningPathNodeVO(node.getId(), node.getCourseId(),
                    course == null ? null : course.getTitle(), node.getTitle(), node.getDescription(),
                    node.getPrerequisiteId(), node.getSeq(), completed, node.getPrerequisiteId() == null);
        }).collect(Collectors.toCollection(java.util.ArrayList::new));
        for (int i = 0; i < result.size(); i++) {
            LearningPathNodeVO node = result.get(i);
            if (node.prerequisiteId() != null) {
                result.set(i, new LearningPathNodeVO(node.id(), node.courseId(), node.courseTitle(), node.title(),
                        node.description(), node.prerequisiteId(), node.seq(), node.completed(),
                        nodeCompletion.getOrDefault(node.prerequisiteId(), false)));
            }
        }
        return new LearningPathDetailVO(path.getId(), path.getTitle(), path.getDescription(), result);
    }

    @Override
    @Transactional
    public LearningPathSummaryVO createPath(LearningPathRequest request, CurrentUser user) {
        requireTeacher(user);
        LearningPath path = new LearningPath();
        path.setTitle(request.title().trim());
        path.setDescription(request.description());
        path.setCreatedBy(user.id());
        pathMapper.insert(path);
        return new LearningPathSummaryVO(path.getId(), path.getTitle(), path.getDescription(), 0);
    }

    @Override
    @Transactional
    public LearningPathDetailVO addNode(Long pathId, LearningPathNodeRequest request, CurrentUser user) {
        LearningPath path = requireManagedPath(pathId, user);
        validateNode(pathId, null, request, user);
        LearningPathNode node = new LearningPathNode();
        node.setPathId(pathId);
        applyNode(node, request);
        nodeMapper.insert(node);
        return detail(path.getId(), user);
    }

    @Override
    @Transactional
    public LearningPathDetailVO updateNode(Long pathId, Long nodeId, LearningPathNodeRequest request, CurrentUser user) {
        LearningPath path = requireManagedPath(pathId, user);
        LearningPathNode node = requireNode(pathId, nodeId);
        validateNode(pathId, nodeId, request, user);
        applyNode(node, request);
        nodeMapper.updateById(node);
        return detail(path.getId(), user);
    }

    @Override
    @Transactional
    public void deleteNode(Long pathId, Long nodeId, CurrentUser user) {
        requireManagedPath(pathId, user);
        requireNode(pathId, nodeId);
        Long children = nodeMapper.selectCount(Wrappers.<LearningPathNode>lambdaQuery()
                .eq(LearningPathNode::getPrerequisiteId, nodeId));
        if (children > 0) {
            throw new BizException(400, "请先删除或调整该节点的后继节点");
        }
        nodeMapper.deleteById(nodeId);
    }

    private Map<Long, Boolean> completion(Long userId, List<Long> courseIds) {
        if (userId == null || courseIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Long> totals = chapterMapper.selectList(Wrappers.<CourseChapter>lambdaQuery()
                        .in(CourseChapter::getCourseId, courseIds)).stream()
                .collect(Collectors.groupingBy(CourseChapter::getCourseId, Collectors.counting()));
        Map<Long, Long> completed = progressMapper.selectList(Wrappers.<LearningProgress>lambdaQuery()
                        .eq(LearningProgress::getUserId, userId)
                        .in(LearningProgress::getCourseId, courseIds)
                        .isNotNull(LearningProgress::getCompletedAt)).stream()
                .collect(Collectors.groupingBy(LearningProgress::getCourseId, Collectors.counting()));
        return courseIds.stream().collect(Collectors.toMap(Function.identity(), courseId -> {
            long total = totals.getOrDefault(courseId, 0L);
            return total > 0 && completed.getOrDefault(courseId, 0L) >= total;
        }));
    }

    private void validateNode(Long pathId, Long nodeId, LearningPathNodeRequest request, CurrentUser user) {
        Course course = courseMapper.selectById(request.courseId());
        if (course == null) {
            throw new BizException(404, "节点课程不存在");
        }
        if (!"ADMIN".equals(user.role()) && !Objects.equals(course.getTeacherId(), user.id())) {
            throw new BizException(403, "传承人只能配置自己课程的路径节点");
        }
        if (request.prerequisiteId() == null) {
            return;
        }
        LearningPathNode prerequisite = requireNode(pathId, request.prerequisiteId());
        Set<Long> visited = new HashSet<>();
        LearningPathNode current = prerequisite;
        while (current != null) {
            if (!visited.add(current.getId()) || Objects.equals(current.getId(), nodeId)) {
                throw new BizException(400, "前置关系不能形成循环依赖");
            }
            current = current.getPrerequisiteId() == null ? null : nodeMapper.selectById(current.getPrerequisiteId());
        }
    }

    private void applyNode(LearningPathNode node, LearningPathNodeRequest request) {
        node.setCourseId(request.courseId());
        node.setTitle(request.title().trim());
        node.setDescription(request.description());
        node.setPrerequisiteId(request.prerequisiteId());
        node.setSeq(request.seq() == null ? 0 : request.seq());
    }

    private LearningPath requirePath(Long pathId) {
        LearningPath path = pathMapper.selectById(pathId);
        if (path == null) {
            throw new BizException(404, "学习路径不存在");
        }
        return path;
    }

    private LearningPath requireManagedPath(Long pathId, CurrentUser user) {
        requireTeacher(user);
        LearningPath path = requirePath(pathId);
        if (!canManagePath(user, path)) {
            throw new BizException(403, "只能配置自己创建的学习路径");
        }
        return path;
    }

    private LearningPathNode requireNode(Long pathId, Long nodeId) {
        LearningPathNode node = nodeMapper.selectById(nodeId);
        if (node == null || !pathId.equals(node.getPathId())) {
            throw new BizException(404, "路径节点不存在");
        }
        return node;
    }

    private boolean canManagePath(CurrentUser user, LearningPath path) {
        return user != null && ("ADMIN".equals(user.role())
                || ("MASTER".equals(user.role()) && Objects.equals(user.id(), path.getCreatedBy())));
    }

    private void requireTeacher(CurrentUser user) {
        if (user == null || !("ADMIN".equals(user.role()) || "MASTER".equals(user.role()))) {
            throw new BizException(403, "需要传承人或管理员权限");
        }
    }
}
