package com.chengyi.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.dto.LearningNoteVO;
import com.chengyi.dto.NoteRequest;
import com.chengyi.dto.PracticeRequest;
import com.chengyi.dto.PracticeSubmissionVO;
import com.chengyi.entity.Course;
import com.chengyi.entity.CourseChapter;
import com.chengyi.entity.LearningNote;
import com.chengyi.entity.PracticeSubmission;
import com.chengyi.entity.Work;
import com.chengyi.mapper.CourseChapterMapper;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.LearningNoteMapper;
import com.chengyi.mapper.PracticeSubmissionMapper;
import com.chengyi.mapper.WorkMapper;
import com.chengyi.service.LearningResourceService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class LearningResourceServiceImpl implements LearningResourceService {
    private final LearningNoteMapper noteMapper;
    private final PracticeSubmissionMapper practiceMapper;
    private final CourseMapper courseMapper;
    private final CourseChapterMapper chapterMapper;
    private final WorkMapper workMapper;

    public LearningResourceServiceImpl(LearningNoteMapper noteMapper, PracticeSubmissionMapper practiceMapper,
                                       CourseMapper courseMapper, CourseChapterMapper chapterMapper,
                                       WorkMapper workMapper) {
        this.noteMapper = noteMapper;
        this.practiceMapper = practiceMapper;
        this.courseMapper = courseMapper;
        this.chapterMapper = chapterMapper;
        this.workMapper = workMapper;
    }

    @Override
    public List<LearningNoteVO> notes(Long userId, Long courseId, Long chapterId) {
        requireChapter(courseId, chapterId);
        return noteMapper.selectList(Wrappers.<LearningNote>lambdaQuery()
                        .eq(LearningNote::getUserId, userId)
                        .eq(LearningNote::getCourseId, courseId)
                        .eq(LearningNote::getChapterId, chapterId)
                        .orderByAsc(LearningNote::getPosition)
                        .orderByDesc(LearningNote::getId)).stream()
                .map(this::toNoteVO).toList();
    }

    @Override
    @Transactional
    public LearningNoteVO createNote(Long userId, NoteRequest request) {
        requireChapter(request.courseId(), request.chapterId());
        LearningNote note = new LearningNote();
        note.setUserId(userId);
        applyNote(note, request);
        noteMapper.insert(note);
        return toNoteVO(note);
    }

    @Override
    @Transactional
    public LearningNoteVO updateNote(Long userId, Long noteId, NoteRequest request) {
        LearningNote note = requireOwnNote(userId, noteId);
        if (!Objects.equals(note.getCourseId(), request.courseId())
                || !Objects.equals(note.getChapterId(), request.chapterId())) {
            throw new BizException(400, "不能移动笔记到其他章节");
        }
        requireChapter(request.courseId(), request.chapterId());
        applyNote(note, request);
        noteMapper.updateById(note);
        return toNoteVO(note);
    }

    @Override
    @Transactional
    public void deleteNote(Long userId, Long noteId) {
        noteMapper.deleteById(requireOwnNote(userId, noteId).getId());
    }

    @Override
    public List<PracticeSubmissionVO> practices(Long userId, Long courseId, Long chapterId) {
        requireChapter(courseId, chapterId);
        List<PracticeSubmission> submissions = practiceMapper.selectList(Wrappers.<PracticeSubmission>lambdaQuery()
                .eq(PracticeSubmission::getUserId, userId)
                .eq(PracticeSubmission::getCourseId, courseId)
                .eq(PracticeSubmission::getChapterId, chapterId)
                .orderByDesc(PracticeSubmission::getId));
        Set<Long> workIds = submissions.stream().map(PracticeSubmission::getWorkId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Work> works = workIds.isEmpty() ? Map.of() : workMapper.selectBatchIds(workIds).stream()
                .collect(Collectors.toMap(Work::getId, Function.identity()));
        return submissions.stream().map(item -> toPracticeVO(item, works.get(item.getWorkId()))).toList();
    }

    @Override
    @Transactional
    public PracticeSubmissionVO submitPractice(Long userId, PracticeRequest request) {
        requireChapter(request.courseId(), request.chapterId());
        Work work = null;
        if (request.workId() != null) {
            work = workMapper.selectById(request.workId());
            if (work == null || !userId.equals(work.getUserId())) {
                throw new BizException(403, "只能关联自己创建的作品");
            }
        }
        PracticeSubmission submission = new PracticeSubmission();
        submission.setUserId(userId);
        submission.setCourseId(request.courseId());
        submission.setChapterId(request.chapterId());
        submission.setWorkId(request.workId());
        submission.setImageUrl(request.imageUrl().trim());
        submission.setRemark(request.remark());
        submission.setCreatedAt(LocalDateTime.now());
        practiceMapper.insert(submission);
        return toPracticeVO(submission, work);
    }

    private void requireChapter(Long courseId, Long chapterId) {
        Course course = courseMapper.selectById(courseId);
        CourseChapter chapter = chapterMapper.selectById(chapterId);
        if (course == null || !"PUBLISHED".equals(course.getStatus())
                || chapter == null || !courseId.equals(chapter.getCourseId())) {
            throw new BizException(404, "课程章节不存在");
        }
    }

    private LearningNote requireOwnNote(Long userId, Long noteId) {
        LearningNote note = noteMapper.selectById(noteId);
        if (note == null) {
            throw new BizException(404, "笔记不存在");
        }
        if (!userId.equals(note.getUserId())) {
            throw new BizException(403, "无权操作他人的笔记");
        }
        return note;
    }

    private void applyNote(LearningNote note, NoteRequest request) {
        note.setCourseId(request.courseId());
        note.setChapterId(request.chapterId());
        note.setContent(request.content().trim());
        note.setPosition(request.position() == null ? 0 : request.position());
    }

    private LearningNoteVO toNoteVO(LearningNote note) {
        return new LearningNoteVO(note.getId(), note.getCourseId(), note.getChapterId(), note.getContent(),
                note.getPosition(), note.getCreatedAt(), note.getUpdatedAt());
    }

    private PracticeSubmissionVO toPracticeVO(PracticeSubmission submission, Work work) {
        return new PracticeSubmissionVO(submission.getId(), submission.getCourseId(), submission.getChapterId(),
                submission.getWorkId(), submission.getImageUrl(), submission.getRemark(), submission.getCreatedAt(),
                work == null ? null : work.getStatus(), work == null ? null : work.getAiScore());
    }
}
