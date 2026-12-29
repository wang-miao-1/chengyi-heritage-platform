package com.chengyi.service;

import com.chengyi.dto.CourseQuizStatsVO;
import com.chengyi.dto.CourseQuizUpsertRequest;
import com.chengyi.dto.CourseQuizVO;
import com.chengyi.dto.PublicCourseQuizVO;
import com.chengyi.dto.QuizAttemptRequest;
import com.chengyi.dto.QuizAttemptResultVO;
import com.chengyi.dto.WrongQuestionRetryRequest;
import com.chengyi.dto.WrongQuestionRetryVO;
import com.chengyi.dto.WrongQuestionVO;
import com.chengyi.security.CurrentUser;

import java.util.List;

public interface CourseQuizService {
    CourseQuizVO managedQuiz(Long courseId, CurrentUser user);

    CourseQuizVO upsertManagedQuiz(Long courseId, CourseQuizUpsertRequest request, CurrentUser user);

    void deleteManagedQuiz(Long courseId, CurrentUser user);

    CourseQuizStatsVO managedStats(Long courseId, CurrentUser user);

    PublicCourseQuizVO publicQuizByCourse(Long courseId);

    PublicCourseQuizVO publicQuiz(Long quizId);

    QuizAttemptResultVO submitAttempt(Long quizId, Long userId, QuizAttemptRequest request);

    List<QuizAttemptResultVO> myAttempts(Long quizId, Long userId);

    List<WrongQuestionVO> myWrongQuestions(Long userId, Long courseId);

    WrongQuestionRetryVO retryWrongQuestion(Long wrongId, Long userId, WrongQuestionRetryRequest request);
}
