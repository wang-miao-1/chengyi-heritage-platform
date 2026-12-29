package com.chengyi.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.chengyi.common.BizException;
import com.chengyi.dto.CourseQuizStatsVO;
import com.chengyi.dto.CourseQuizUpsertRequest;
import com.chengyi.dto.CourseQuizVO;
import com.chengyi.dto.PublicCourseQuizVO;
import com.chengyi.dto.PublicQuizQuestionVO;
import com.chengyi.dto.QuizAnswerRequest;
import com.chengyi.dto.QuizAttemptRequest;
import com.chengyi.dto.QuizAttemptResultVO;
import com.chengyi.dto.QuizQuestionRequest;
import com.chengyi.dto.WrongQuestionRetryRequest;
import com.chengyi.dto.WrongQuestionRetryVO;
import com.chengyi.entity.Course;
import com.chengyi.entity.CourseQuiz;
import com.chengyi.entity.QuizAttempt;
import com.chengyi.entity.QuizAttemptAnswer;
import com.chengyi.entity.QuizQuestion;
import com.chengyi.entity.User;
import com.chengyi.entity.WrongQuestion;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.CourseQuizMapper;
import com.chengyi.mapper.QuizAttemptAnswerMapper;
import com.chengyi.mapper.QuizAttemptMapper;
import com.chengyi.mapper.QuizQuestionMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.mapper.WrongQuestionMapper;
import com.chengyi.security.CurrentUser;
import com.chengyi.service.impl.CourseQuizServiceImpl;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourseQuizServiceImplTest {
    private static final long QUIZ_ID = 1L;
    private static final long COURSE_ID = 3L;
    private static final long USER_ID = 9L;
    private static final ObjectMapper JSON = new ObjectMapper();

    @Mock private CourseQuizMapper quizMapper;
    @Mock private QuizQuestionMapper questionMapper;
    @Mock private QuizAttemptMapper attemptMapper;
    @Mock private QuizAttemptAnswerMapper answerMapper;
    @Mock private WrongQuestionMapper wrongQuestionMapper;
    @Mock private CourseMapper courseMapper;
    @Mock private UserMapper userMapper;

    private CourseQuizServiceImpl quizService;

    @BeforeEach
    void setUp() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, CourseQuiz.class);
        TableInfoHelper.initTableInfo(assistant, QuizQuestion.class);
        TableInfoHelper.initTableInfo(assistant, QuizAttempt.class);
        TableInfoHelper.initTableInfo(assistant, QuizAttemptAnswer.class);
        TableInfoHelper.initTableInfo(assistant, WrongQuestion.class);
        quizService = new CourseQuizServiceImpl(quizMapper, questionMapper, attemptMapper, answerMapper,
                wrongQuestionMapper, courseMapper, userMapper, JSON);
    }

    @Test
    void submitGradesMultipleChoiceAsSetAndStoresMissingAnswerAsEmpty() {
        QuizQuestion multiple = question(11L, "MULTIPLE", List.of("A", "B", "C"), List.of("A", "C"), 1);
        QuizQuestion single = question(12L, "SINGLE", List.of("对", "错"), List.of("对"), 2);
        prepareAttempt(List.of(multiple, single));
        when(attemptMapper.insert(any(QuizAttempt.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, QuizAttempt.class).setId(100L);
            return 1;
        });
        QuizAttemptRequest request = new QuizAttemptRequest(List.of(
                new QuizAnswerRequest(11L, List.of("C", "A"))));

        QuizAttemptResultVO result = quizService.submitAttempt(QUIZ_ID, USER_ID, request);

        assertEquals(100L, result.attemptId());
        assertEquals(1, result.correctCount());
        assertEquals(2, result.questionCount());
        assertEquals(new BigDecimal("50.00"), result.score());
        assertFalse(result.passed());
        assertEquals(2, result.answers().size());
        assertTrue(result.answers().get(0).correct());
        assertEquals(List.of("C", "A"), result.answers().get(0).selectedOptions());
        assertFalse(result.answers().get(1).correct());
        assertEquals(List.of(), result.answers().get(1).selectedOptions());

        ArgumentCaptor<QuizAttemptAnswer> answers = ArgumentCaptor.forClass(QuizAttemptAnswer.class);
        verify(answerMapper, times(2)).insert(answers.capture());
        assertEquals(100L, answers.getAllValues().get(0).getAttemptId());
        assertEquals("[]", answers.getAllValues().get(1).getSelectedOptionsJson());
        assertFalse(answers.getAllValues().get(1).getIsCorrect());

        ArgumentCaptor<WrongQuestion> wrong = ArgumentCaptor.forClass(WrongQuestion.class);
        verify(wrongQuestionMapper).insert(wrong.capture());
        assertEquals(12L, wrong.getValue().getQuestionId());
        assertEquals("ACTIVE", wrong.getValue().getStatus());
        assertEquals(1, wrong.getValue().getWrongCount());
        assertEquals(0, wrong.getValue().getRetryCount());
    }

    @Test
    void laterCorrectSubmissionMarksActiveWrongQuestionMastered() {
        QuizQuestion single = question(11L, "SINGLE", List.of("A", "B"), List.of("A"), 1);
        prepareAttempt(List.of(single));
        WrongQuestion wrong = wrongQuestion(55L, 11L, "ACTIVE");
        wrong.setWrongCount(2);
        wrong.setRetryCount(1);
        when(wrongQuestionMapper.selectList(any())).thenReturn(List.of(wrong));

        QuizAttemptResultVO result = quizService.submitAttempt(QUIZ_ID, USER_ID,
                new QuizAttemptRequest(List.of(new QuizAnswerRequest(11L, List.of("A")))));

        assertEquals(new BigDecimal("100.00"), result.score());
        assertTrue(result.passed());
        verify(wrongQuestionMapper).updateById(wrong);
        verify(wrongQuestionMapper, never()).insert(any(WrongQuestion.class));
        assertEquals("MASTERED", wrong.getStatus());
        assertNotNull(wrong.getMasteredAt());
        assertEquals(2, wrong.getWrongCount());
        assertEquals(1, wrong.getRetryCount());
    }

    @Test
    void publicQuestionModelCannotExposeCorrectOptionsOrExplanation() {
        QuizQuestion question = question(11L, "SINGLE", List.of("A", "B"), List.of("A"), 1);
        when(quizMapper.selectById(QUIZ_ID)).thenReturn(quiz("PUBLISHED"));
        when(courseMapper.selectById(COURSE_ID)).thenReturn(course(USER_ID, "PUBLISHED"));
        when(questionMapper.selectList(any())).thenReturn(List.of(question));

        PublicCourseQuizVO result = quizService.publicQuiz(QUIZ_ID);

        assertEquals(QUIZ_ID, result.id());
        PublicQuizQuestionVO publicQuestion = result.questions().get(0);
        assertEquals(List.of("A", "B"), publicQuestion.options());
        Set<String> fields = java.util.Arrays.stream(PublicQuizQuestionVO.class.getRecordComponents())
                .map(java.lang.reflect.RecordComponent::getName).collect(Collectors.toSet());
        assertEquals(Set.of("id", "questionType", "stem", "options", "seq"), fields);
        assertFalse(fields.contains("correctOptions"));
        assertFalse(fields.contains("explanation"));
    }

    @Test
    void masterCannotManageAnotherTeachersCourseAndLearnerCannotManageQuizzes() {
        when(courseMapper.selectById(COURSE_ID)).thenReturn(course(8L, "PUBLISHED"));

        BizException ownership = assertThrows(BizException.class,
                () -> quizService.managedQuiz(COURSE_ID, new CurrentUser(USER_ID, "MASTER")));
        BizException role = assertThrows(BizException.class,
                () -> quizService.managedQuiz(COURSE_ID, new CurrentUser(USER_ID, "LEARNER")));

        assertEquals(403, ownership.getCode());
        assertEquals(403, role.getCode());
        verifyNoInteractions(quizMapper);
    }

    @Test
    void attemptedQuizRejectsQuestionContentChanges() {
        CourseQuiz quiz = quiz("PUBLISHED");
        QuizQuestion old = question(11L, "SINGLE", List.of("A", "B"), List.of("A"), 1);
        prepareExistingAttemptedQuiz(quiz, old);
        CourseQuizUpsertRequest request = upsertRequest("原测验", 60, "PUBLISHED",
                questionRequest(11L, "SINGLE", "修改后的题干", List.of("A", "B"), List.of("A"), "解析"));

        BizException error = assertThrows(BizException.class,
                () -> quizService.upsertManagedQuiz(COURSE_ID, request, master()));

        assertEquals(409, error.getCode());
        verify(quizMapper, never()).updateById(any(CourseQuiz.class));
        verify(questionMapper, never()).updateById(any(QuizQuestion.class));
    }

    @Test
    void attemptedQuizAllowsMetadataAndExplanationChangesOnly() {
        CourseQuiz quiz = quiz("PUBLISHED");
        QuizQuestion old = question(11L, "SINGLE", List.of("A", "B"), List.of("A"), 1);
        prepareExistingAttemptedQuiz(quiz, old);
        CourseQuizUpsertRequest request = upsertRequest("新标题", 70, "DRAFT",
                questionRequest(11L, "SINGLE", old.getStem(), List.of("A", "B"), List.of("A"), "新的解析"));

        CourseQuizVO result = quizService.upsertManagedQuiz(COURSE_ID, request, master());

        assertEquals("新标题", result.title());
        assertEquals(70, result.passScore());
        assertEquals("DRAFT", result.status());
        assertEquals("新的解析", result.questions().get(0).explanation());
        assertEquals(List.of("A"), result.questions().get(0).correctOptions());
        verify(quizMapper).updateById(quiz);
        verify(questionMapper).updateById(old);
        verify(questionMapper, never()).insert(any(QuizQuestion.class));
        verify(questionMapper, never()).deleteById(any(Long.class));
    }

    @Test
    void invalidDuplicateForeignAndSingleChoiceMultipleAnswersAreRejected() {
        QuizQuestion multiple = question(11L, "MULTIPLE", List.of("A", "B", "C"), List.of("A", "B"), 1);
        prepareAttempt(List.of(multiple));
        List<QuizAttemptRequest> invalidRequests = List.of(
                new QuizAttemptRequest(List.of(new QuizAnswerRequest(11L, List.of("A")),
                        new QuizAnswerRequest(11L, List.of("B")))),
                new QuizAttemptRequest(List.of(new QuizAnswerRequest(99L, List.of("A")))),
                new QuizAttemptRequest(List.of(new QuizAnswerRequest(11L, List.of("A", "A")))),
                new QuizAttemptRequest(List.of(new QuizAnswerRequest(11L, List.of("D")))));

        for (QuizAttemptRequest request : invalidRequests) {
            BizException error = assertThrows(BizException.class,
                    () -> quizService.submitAttempt(QUIZ_ID, USER_ID, request));
            assertEquals(400, error.getCode());
        }
        verify(attemptMapper, never()).insert(any(QuizAttempt.class));
        verifyNoInteractions(wrongQuestionMapper);
    }

    @Test
    void singleChoiceRejectsMoreThanOneSelectedOption() {
        QuizQuestion single = question(11L, "SINGLE", List.of("A", "B"), List.of("A"), 1);
        prepareAttempt(List.of(single));

        BizException error = assertThrows(BizException.class, () -> quizService.submitAttempt(QUIZ_ID, USER_ID,
                new QuizAttemptRequest(List.of(new QuizAnswerRequest(11L, List.of("A", "B"))))));

        assertEquals(400, error.getCode());
        verify(attemptMapper, never()).insert(any(QuizAttempt.class));
    }

    @Test
    void retryCorrectAnswerMastersWrongQuestionWithoutIncreasingWrongCount() {
        WrongQuestion wrong = wrongQuestion(55L, 11L, "ACTIVE");
        wrong.setWrongCount(2);
        wrong.setRetryCount(1);
        prepareRetry(wrong, question(11L, "SINGLE", List.of("A", "B"), List.of("A"), 1));

        WrongQuestionRetryVO result = quizService.retryWrongQuestion(55L, USER_ID,
                new WrongQuestionRetryRequest(List.of("A")));

        assertTrue(result.correct());
        assertEquals("MASTERED", result.status());
        assertEquals(2, result.wrongCount());
        assertEquals(2, result.retryCount());
        assertEquals(List.of("A"), result.correctOptions());
        assertNotNull(result.masteredAt());
        verify(wrongQuestionMapper).updateById(wrong);
    }

    @Test
    void retryWrongAnswerIncrementsWrongAndRetryCounts() {
        WrongQuestion wrong = wrongQuestion(55L, 11L, "ACTIVE");
        wrong.setWrongCount(2);
        wrong.setRetryCount(1);
        LocalDateTime previousWrongAt = wrong.getLastWrongAt();
        prepareRetry(wrong, question(11L, "SINGLE", List.of("A", "B"), List.of("A"), 1));

        WrongQuestionRetryVO result = quizService.retryWrongQuestion(55L, USER_ID,
                new WrongQuestionRetryRequest(List.of("B")));

        assertFalse(result.correct());
        assertEquals("ACTIVE", result.status());
        assertEquals(3, result.wrongCount());
        assertEquals(2, result.retryCount());
        assertTrue(wrong.getLastWrongAt().isAfter(previousWrongAt));
        assertNull(result.masteredAt());
    }

    @Test
    void masteredOrAnotherUsersWrongQuestionCannotBeRetried() {
        WrongQuestion mastered = wrongQuestion(55L, 11L, "MASTERED");
        mastered.setMasteredAt(LocalDateTime.now());
        when(userMapper.lockById(USER_ID)).thenReturn(new User(), new User());
        when(wrongQuestionMapper.selectById(55L)).thenReturn(mastered);
        WrongQuestion otherUsers = wrongQuestion(56L, 11L, "ACTIVE");
        otherUsers.setUserId(8L);
        when(wrongQuestionMapper.selectById(56L)).thenReturn(otherUsers);

        BizException masteredError = assertThrows(BizException.class, () -> quizService.retryWrongQuestion(
                55L, USER_ID, new WrongQuestionRetryRequest(List.of("A"))));
        BizException ownershipError = assertThrows(BizException.class, () -> quizService.retryWrongQuestion(
                56L, USER_ID, new WrongQuestionRetryRequest(List.of("A"))));

        assertEquals(409, masteredError.getCode());
        assertEquals(404, ownershipError.getCode());
        verifyNoInteractions(questionMapper);
        verify(wrongQuestionMapper, never()).updateById(any(WrongQuestion.class));
    }

    @Test
    void statsUseDistinctLearnersAndTwoDecimalRates() {
        CourseQuiz quiz = quiz("PUBLISHED");
        when(courseMapper.selectById(COURSE_ID)).thenReturn(course(USER_ID, "PUBLISHED"));
        when(quizMapper.selectOne(any())).thenReturn(quiz);
        List<QuizQuestion> questions = List.of(
                question(11L, "SINGLE", List.of("A", "B"), List.of("A"), 1),
                question(12L, "SINGLE", List.of("A", "B"), List.of("A"), 2));
        when(questionMapper.selectList(any())).thenReturn(questions);
        when(attemptMapper.selectList(any())).thenReturn(List.of(
                attempt(101L, 9L, "100.00", true), attempt(102L, 8L, "50.00", false),
                attempt(103L, 9L, "50.00", false)));
        when(answerMapper.selectList(any())).thenReturn(List.of(
                answer(101L, 11L, true), answer(101L, 12L, true),
                answer(102L, 11L, true), answer(102L, 12L, false),
                answer(103L, 11L, false), answer(103L, 12L, false)));

        CourseQuizStatsVO result = quizService.managedStats(COURSE_ID, master());

        assertEquals(3L, result.attemptCount());
        assertEquals(2L, result.learnerCount());
        assertEquals(new BigDecimal("66.67"), result.averageScore());
        assertEquals(new BigDecimal("33.33"), result.passRate());
        assertEquals(3L, result.questions().get(0).answerCount());
        assertEquals(2L, result.questions().get(0).correctCount());
        assertEquals(new BigDecimal("66.67"), result.questions().get(0).accuracyRate());
        assertEquals(new BigDecimal("33.33"), result.questions().get(1).accuracyRate());
    }

    @Test
    void deleteRejectsAttemptsOrWrongQuestionReferences() {
        CourseQuiz quiz = quiz("DRAFT");
        when(courseMapper.selectById(COURSE_ID)).thenReturn(course(USER_ID, "PUBLISHED"));
        when(quizMapper.selectOne(any())).thenReturn(quiz);
        when(quizMapper.lockById(QUIZ_ID)).thenReturn(quiz);
        when(attemptMapper.selectCount(any())).thenReturn(1L, 0L);
        when(wrongQuestionMapper.selectCount(any())).thenReturn(1L);

        BizException attempts = assertThrows(BizException.class,
                () -> quizService.deleteManagedQuiz(COURSE_ID, master()));
        BizException wrongs = assertThrows(BizException.class,
                () -> quizService.deleteManagedQuiz(COURSE_ID, master()));

        assertEquals(409, attempts.getCode());
        assertEquals(409, wrongs.getCode());
        verify(quizMapper, never()).deleteById(any(Long.class));
    }

    @Test
    void quizConfigurationRejectsDuplicateOptionsAndInvalidCorrectAnswers() {
        when(courseMapper.selectById(COURSE_ID)).thenReturn(course(USER_ID, "PUBLISHED"));
        List<CourseQuizUpsertRequest> invalid = List.of(
                upsertRequest("测验", 60, "DRAFT", questionRequest(null, "SINGLE", "题干",
                        List.of("A", "A"), List.of("A"), null)),
                upsertRequest("测验", 60, "DRAFT", questionRequest(null, "SINGLE", "题干",
                        List.of("A", "B"), List.of("C"), null)),
                upsertRequest("测验", 60, "DRAFT", questionRequest(null, "SINGLE", "题干",
                        List.of("A", "B"), List.of("A", "B"), null)),
                upsertRequest("测验", 60, "DRAFT", questionRequest(null, null, "题干",
                        List.of("A", "B"), List.of("A"), null)));

        for (CourseQuizUpsertRequest request : invalid) {
            BizException error = assertThrows(BizException.class,
                    () -> quizService.upsertManagedQuiz(COURSE_ID, request, master()));
            assertEquals(400, error.getCode());
        }
        verifyNoInteractions(quizMapper, questionMapper);
    }

    private void prepareAttempt(List<QuizQuestion> questions) {
        when(quizMapper.lockById(QUIZ_ID)).thenReturn(quiz("PUBLISHED"));
        when(courseMapper.selectById(COURSE_ID)).thenReturn(course(7L, "PUBLISHED"));
        when(userMapper.lockById(USER_ID)).thenReturn(new User());
        when(questionMapper.selectList(any())).thenReturn(questions);
    }

    private void prepareExistingAttemptedQuiz(CourseQuiz quiz, QuizQuestion question) {
        when(courseMapper.selectById(COURSE_ID)).thenReturn(course(USER_ID, "PUBLISHED"));
        when(quizMapper.selectOne(any())).thenReturn(quiz);
        when(quizMapper.lockById(QUIZ_ID)).thenReturn(quiz);
        when(attemptMapper.selectCount(any())).thenReturn(1L);
        when(questionMapper.selectList(any())).thenReturn(List.of(question));
    }

    private void prepareRetry(WrongQuestion wrong, QuizQuestion question) {
        when(userMapper.lockById(USER_ID)).thenReturn(new User());
        when(wrongQuestionMapper.selectById(wrong.getId())).thenReturn(wrong);
        when(questionMapper.selectById(question.getId())).thenReturn(question);
        when(quizMapper.selectById(QUIZ_ID)).thenReturn(quiz("PUBLISHED"));
        when(courseMapper.selectById(COURSE_ID)).thenReturn(course(7L, "PUBLISHED"));
    }

    private CurrentUser master() {
        return new CurrentUser(USER_ID, "MASTER");
    }

    private Course course(Long teacherId, String status) {
        Course course = new Course();
        course.setId(COURSE_ID);
        course.setTeacherId(teacherId);
        course.setStatus(status);
        return course;
    }

    private CourseQuiz quiz(String status) {
        CourseQuiz quiz = new CourseQuiz();
        quiz.setId(QUIZ_ID);
        quiz.setCourseId(COURSE_ID);
        quiz.setTitle("课程测验");
        quiz.setPassScore(60);
        quiz.setStatus(status);
        return quiz;
    }

    private QuizQuestion question(Long id, String type, List<String> options, List<String> correct, int seq) {
        QuizQuestion question = new QuizQuestion();
        question.setId(id);
        question.setQuizId(QUIZ_ID);
        question.setQuestionType(type);
        question.setStem("题目" + id);
        question.setOptionsJson(json(options));
        question.setCorrectOptionsJson(json(correct));
        question.setExplanation("解析" + id);
        question.setSeq(seq);
        return question;
    }

    private WrongQuestion wrongQuestion(Long id, Long questionId, String status) {
        WrongQuestion wrong = new WrongQuestion();
        wrong.setId(id);
        wrong.setUserId(USER_ID);
        wrong.setCourseId(COURSE_ID);
        wrong.setQuizId(QUIZ_ID);
        wrong.setQuestionId(questionId);
        wrong.setStatus(status);
        wrong.setWrongCount(1);
        wrong.setRetryCount(0);
        wrong.setLastWrongAt(LocalDateTime.now().minusDays(1));
        wrong.setCreatedAt(LocalDateTime.now().minusDays(1));
        wrong.setUpdatedAt(LocalDateTime.now().minusDays(1));
        return wrong;
    }

    private QuizAttempt attempt(Long id, Long userId, String score, boolean passed) {
        QuizAttempt attempt = new QuizAttempt();
        attempt.setId(id);
        attempt.setQuizId(QUIZ_ID);
        attempt.setUserId(userId);
        attempt.setScore(new BigDecimal(score));
        attempt.setPassed(passed);
        attempt.setQuestionCount(2);
        attempt.setSubmittedAt(LocalDateTime.now());
        return attempt;
    }

    private QuizAttemptAnswer answer(Long attemptId, Long questionId, boolean correct) {
        QuizAttemptAnswer answer = new QuizAttemptAnswer();
        answer.setAttemptId(attemptId);
        answer.setQuestionId(questionId);
        answer.setSelectedOptionsJson("[]");
        answer.setIsCorrect(correct);
        return answer;
    }

    private CourseQuizUpsertRequest upsertRequest(String title, int passScore, String status,
                                                   QuizQuestionRequest question) {
        return new CourseQuizUpsertRequest(title, passScore, status, List.of(question));
    }

    private QuizQuestionRequest questionRequest(Long id, String type, String stem, List<String> options,
                                                List<String> correct, String explanation) {
        return new QuizQuestionRequest(id, type, stem, options, correct, explanation);
    }

    private String json(List<String> values) {
        try {
            return JSON.writeValueAsString(values);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
