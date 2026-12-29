package com.chengyi.service;

import com.chengyi.common.BizException;
import com.chengyi.dto.LearningPathNodeRequest;
import com.chengyi.entity.Course;
import com.chengyi.entity.LearningPath;
import com.chengyi.entity.LearningPathNode;
import com.chengyi.mapper.CourseChapterMapper;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.LearningPathMapper;
import com.chengyi.mapper.LearningPathNodeMapper;
import com.chengyi.mapper.LearningProgressMapper;
import com.chengyi.security.CurrentUser;
import com.chengyi.service.impl.LearningPathServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LearningPathServiceImplTest {

    private static final CurrentUser MASTER = new CurrentUser(7L, "MASTER");

    @Mock private LearningPathMapper pathMapper;
    @Mock private LearningPathNodeMapper nodeMapper;
    @Mock private CourseMapper courseMapper;
    @Mock private CourseChapterMapper chapterMapper;
    @Mock private LearningProgressMapper progressMapper;
    @InjectMocks private LearningPathServiceImpl learningPathService;

    @Test
    void addNodeRejectsPrerequisiteFromAnotherPath() {
        when(pathMapper.selectById(1L)).thenReturn(managedPath());
        when(courseMapper.selectById(3L)).thenReturn(courseOwnedByMaster());
        LearningPathNode foreignPrerequisite = node(20L, 2L, null);
        when(nodeMapper.selectById(20L)).thenReturn(foreignPrerequisite);
        LearningPathNodeRequest request = request(20L);

        BizException error = assertThrows(BizException.class,
                () -> learningPathService.addNode(1L, request, MASTER));

        assertEquals(404, error.getCode());
        assertEquals("路径节点不存在", error.getMessage());
        verify(nodeMapper, never()).insert(any(LearningPathNode.class));
    }

    @Test
    void updateNodeRejectsIndirectCircularDependency() {
        when(pathMapper.selectById(1L)).thenReturn(managedPath());
        when(courseMapper.selectById(3L)).thenReturn(courseOwnedByMaster());
        LearningPathNode target = node(10L, 1L, null);
        LearningPathNode prerequisite = node(11L, 1L, 10L);
        when(nodeMapper.selectById(10L)).thenReturn(target);
        when(nodeMapper.selectById(11L)).thenReturn(prerequisite);
        LearningPathNodeRequest request = request(11L);

        BizException error = assertThrows(BizException.class,
                () -> learningPathService.updateNode(1L, 10L, request, MASTER));

        assertEquals(400, error.getCode());
        assertEquals("前置关系不能形成循环依赖", error.getMessage());
        verify(nodeMapper, never()).updateById(any(LearningPathNode.class));
    }

    @Test
    void masterCannotAddNodeForAnotherMastersCourse() {
        when(pathMapper.selectById(1L)).thenReturn(managedPath());
        Course anotherMastersCourse = courseOwnedByMaster();
        anotherMastersCourse.setTeacherId(8L);
        when(courseMapper.selectById(3L)).thenReturn(anotherMastersCourse);
        LearningPathNodeRequest request = request(null);

        BizException error = assertThrows(BizException.class,
                () -> learningPathService.addNode(1L, request, MASTER));

        assertEquals(403, error.getCode());
        assertEquals("传承人只能配置自己课程的路径节点", error.getMessage());
        verify(nodeMapper, never()).insert(any(LearningPathNode.class));
    }

    private LearningPath managedPath() {
        LearningPath path = new LearningPath();
        path.setId(1L);
        path.setCreatedBy(MASTER.id());
        return path;
    }

    private Course courseOwnedByMaster() {
        Course course = new Course();
        course.setId(3L);
        course.setTeacherId(MASTER.id());
        return course;
    }

    private LearningPathNode node(Long id, Long pathId, Long prerequisiteId) {
        LearningPathNode node = new LearningPathNode();
        node.setId(id);
        node.setPathId(pathId);
        node.setPrerequisiteId(prerequisiteId);
        return node;
    }

    private LearningPathNodeRequest request(Long prerequisiteId) {
        return new LearningPathNodeRequest(3L, "剪纸基础", "基础练习", prerequisiteId, 1);
    }
}
