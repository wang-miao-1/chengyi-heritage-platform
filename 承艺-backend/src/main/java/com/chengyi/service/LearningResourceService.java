package com.chengyi.service;

import com.chengyi.dto.LearningNoteVO;
import com.chengyi.dto.NoteRequest;
import com.chengyi.dto.PracticeRequest;
import com.chengyi.dto.PracticeSubmissionVO;

import java.util.List;

public interface LearningResourceService {
    List<LearningNoteVO> notes(Long userId, Long courseId, Long chapterId);
    LearningNoteVO createNote(Long userId, NoteRequest request);
    LearningNoteVO updateNote(Long userId, Long noteId, NoteRequest request);
    void deleteNote(Long userId, Long noteId);
    List<PracticeSubmissionVO> practices(Long userId, Long courseId, Long chapterId);
    PracticeSubmissionVO submitPractice(Long userId, PracticeRequest request);
}
