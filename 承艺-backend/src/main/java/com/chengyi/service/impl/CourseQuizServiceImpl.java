package com.chengyi.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.dto.CourseQuizStatsVO;
import com.chengyi.dto.CourseQuizUpsertRequest;
import com.chengyi.dto.CourseQuizVO;
import com.chengyi.dto.PublicCourseQuizVO;
import com.chengyi.dto.PublicQuizQuestionVO;
import com.chengyi.dto.QuizAnswerRequest;
import com.chengyi.dto.QuizAttemptAnswerVO;
import com.chengyi.dto.QuizAttemptRequest;
import com.chengyi.dto.QuizAttemptResultVO;
import com.chengyi.dto.QuizQuestionRequest;
import com.chengyi.dto.QuizQuestionStatsVO;
import com.chengyi.dto.QuizQuestionVO;
import com.chengyi.dto.WrongQuestionRetryRequest;
import com.chengyi.dto.WrongQuestionRetryVO;
import com.chengyi.dto.WrongQuestionVO;
import com.chengyi.entity.Course;
import com.chengyi.entity.CourseQuiz;
import com.chengyi.entity.QuizAttempt;
import com.chengyi.entity.QuizAttemptAnswer;
import com.chengyi.entity.QuizQuestion;
import com.chengyi.entity.WrongQuestion;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.CourseQuizMapper;
import com.chengyi.mapper.QuizAttemptAnswerMapper;
import com.chengyi.mapper.QuizAttemptMapper;
import com.chengyi.mapper.QuizQuestionMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.mapper.WrongQuestionMapper;
import com.chengyi.security.CurrentUser;
import com.chengyi.service.CourseQuizService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CourseQuizServiceImpl implements CourseQuizService {
    private static final String PUBLISHED = "PUBLISHED";
    private static final String ACTIVE = "ACTIVE";
    private static final String MASTERED = "MASTERED";
    private static final Set<String> QUESTION_TYPES = Set.of("SINGLE", "MULTIPLE", "TRUE_FALSE");
    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {
    };

    private final CourseQuizMapper quizMapper;
    private final QuizQuestionMapper questionMapper;
    private final QuizAttemptMapper attemptMapper;
    private final QuizAttemptAnswerMapper answerMapper;
    private final WrongQuestionMapper wrongQuestionMapper;
    private final CourseMapper courseMapper;
    private final UserMapper userMapper;
    private final ObjectMapper objectMapper;

    public CourseQuizServiceImpl(CourseQuizMapper quizMapper, QuizQuestionMapper questionMapper,
                                 QuizAttemptMapper attemptMapper, QuizAttemptAnswerMapper answerMapper,
                                 WrongQuestionMapper wrongQuestionMapper, CourseMapper courseMapper,
                                 UserMapper userMapper, ObjectMapper objectMapper) {
        this.quizMapper = quizMapper;
        this.questionMapper = questionMapper;
        this.attemptMapper = attemptMapper;
        this.answerMapper = answerMapper;
        this.wrongQuestionMapper = wrongQuestionMapper;
        this.courseMapper = courseMapper;
        this.userMapper = userMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    public CourseQuizVO managedQuiz(Long courseId, CurrentUser user) {
        requireManagedCourse(courseId, user);
        CourseQuiz quiz = findQuizByCourse(courseId);
        return quiz == null ? null : toManagedVO(quiz, loadQuestions(quiz.getId()));
    }

    @Override
    @Transactional
    public CourseQuizVO upsertManagedQuiz(Long courseId, CourseQuizUpsertRequest request, CurrentUser user) {
        requireManagedCourse(courseId, user);
        QuizData data = normalizeQuiz(request);
        CourseQuiz quiz = findQuizByCourse(courseId);
        if (quiz == null) {
            quiz = new CourseQuiz();
            quiz.setCourseId(courseId);
            applyQuiz(quiz, data);
            quizMapper.insert(quiz);
            List<QuizQuestion> questions = new ArrayList<>();
            for (int i = 0; i < data.questions().size(); i++) {
                QuizQuestion question = new QuizQuestion();
                applyQuestion(question, quiz.getId(), data.questions().get(i), i + 1);
                questionMapper.insert(question);
                questions.add(question);
            }
            return toManagedVO(quiz, questions);
        }

        quiz = quizMapper.lockById(quiz.getId());
        if (quiz == null) {
            throw new BizException(404, "课程测验不存在");
        }
        long attemptCount = attemptMapper.selectCount(Wrappers.<QuizAttempt>lambdaQuery()
                .eq(QuizAttempt::getQuizId, quiz.getId()));
        List<QuizQuestion> existing = loadQuestions(quiz.getId());
        if (attemptCount > 0) {
            validateFrozenQuestions(existing, data.questions());
            applyQuiz(quiz, data);
            quizMapper.updateById(quiz);
            for (int i = 0; i < existing.size(); i++) {
                existing.get(i).setExplanation(data.questions().get(i).explanation());
                questionMapper.updateById(existing.get(i));
            }
            return toManagedVO(quiz, existing);
        }

        validateQuestionIds(existing, data.questions());
        applyQuiz(quiz, data);
        quizMapper.updateById(quiz);
        Map<Long, QuizQuestion> existingById = existing.stream()
                .collect(Collectors.toMap(QuizQuestion::getId, Function.identity()));
        int temporarySeq = existing.size() + data.questions().size() + 1;
        for (QuizQuestion question : existing) {
            question.setSeq(temporarySeq++);
            questionMapper.updateById(question);
        }
        Set<Long> retainedIds = data.questions().stream().map(QuestionData::id)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        for (QuizQuestion question : existing) {
            if (!retainedIds.contains(question.getId())) {
                questionMapper.deleteById(question.getId());
            }
        }

        List<QuizQuestion> result = new ArrayList<>();
        for (int i = 0; i < data.questions().size(); i++) {
            QuestionData questionData = data.questions().get(i);
            QuizQuestion question = questionData.id() == null ? new QuizQuestion() : existingById.get(questionData.id());
            applyQuestion(question, quiz.getId(), questionData, i + 1);
            if (questionData.id() == null) {
                questionMapper.insert(question);
            } else {
                questionMapper.updateById(question);
            }
            result.add(question);
        }
        return toManagedVO(quiz, result);
    }

    @Override
    @Transactional
    public void deleteManagedQuiz(Long courseId, CurrentUser user) {
        requireManagedCourse(courseId, user);
        CourseQuiz quiz = findQuizByCourse(courseId);
        if (quiz == null) {
            throw new BizException(404, "课程测验不存在");
        }
        quiz = quizMapper.lockById(quiz.getId());
        if (quiz == null) {
            throw new BizException(404, "课程测验不存在");
        }
        Long attempts = attemptMapper.selectCount(Wrappers.<QuizAttempt>lambdaQuery()
                .eq(QuizAttempt::getQuizId, quiz.getId()));
        if (attempts > 0) {
            throw new BizException(409, "已有作答记录，不能删除测验");
        }
        Long wrongQuestions = wrongQuestionMapper.selectCount(Wrappers.<WrongQuestion>lambdaQuery()
                .eq(WrongQuestion::getQuizId, quiz.getId()));
        if (wrongQuestions > 0) {
            throw new BizException(409, "已有关联错题记录，不能删除测验");
        }
        quizMapper.deleteById(quiz.getId());
    }

    @Override
    public CourseQuizStatsVO managedStats(Long courseId, CurrentUser user) {
        requireManagedCourse(courseId, user);
        CourseQuiz quiz = findQuizByCourse(courseId);
        if (quiz == null) {
            throw new BizException(404, "课程测验不存在");
        }
        List<QuizQuestion> questions = loadQuestions(quiz.getId());
        List<QuizAttempt> attempts = attemptMapper.selectList(Wrappers.<QuizAttempt>lambdaQuery()
                .eq(QuizAttempt::getQuizId, quiz.getId()));
        List<QuizAttemptAnswer> answers = attempts.isEmpty() ? List.of() : answerMapper.selectList(
                Wrappers.<QuizAttemptAnswer>lambdaQuery().in(QuizAttemptAnswer::getAttemptId,
                        attempts.stream().map(QuizAttempt::getId).toList()));
        Map<Long, Long> answerCounts = answers.stream().collect(Collectors.groupingBy(
                QuizAttemptAnswer::getQuestionId, Collectors.counting()));
        Map<Long, Long> correctCounts = answers.stream().filter(answer -> Boolean.TRUE.equals(answer.getIsCorrect()))
                .collect(Collectors.groupingBy(QuizAttemptAnswer::getQuestionId, Collectors.counting()));
        List<QuizQuestionStatsVO> questionStats = questions.stream().map(question -> {
            long answerCount = answerCounts.getOrDefault(question.getId(), 0L);
            long correctCount = correctCounts.getOrDefault(question.getId(), 0L);
            return new QuizQuestionStatsVO(question.getId(), question.getStem(), question.getSeq(),
                    answerCount, correctCount, percentage(correctCount, answerCount));
        }).toList();
        long learnerCount = attempts.stream().map(QuizAttempt::getUserId).distinct().count();
        long passedCount = attempts.stream().filter(attempt -> Boolean.TRUE.equals(attempt.getPassed())).count();
        return new CourseQuizStatsVO(quiz.getId(), (long) attempts.size(), learnerCount,
                averageScore(attempts), percentage(passedCount, attempts.size()), questionStats);
    }

    @Override
    public PublicCourseQuizVO publicQuizByCourse(Long courseId) {
        requirePublishedCourse(courseId);
        CourseQuiz quiz = findQuizByCourse(courseId);
        if (quiz == null || !PUBLISHED.equals(quiz.getStatus())) {
            return null;
        }
        return toPublicVO(quiz, loadQuestions(quiz.getId()));
    }

    @Override
    public PublicCourseQuizVO publicQuiz(Long quizId) {
        CourseQuiz quiz = requirePublicQuiz(quizMapper.selectById(quizId));
        return toPublicVO(quiz, loadQuestions(quiz.getId()));
    }

    @Override
    @Transactional
    public QuizAttemptResultVO submitAttempt(Long quizId, Long userId, QuizAttemptRequest request) {
        CourseQuiz quiz = requirePublicQuiz(quizMapper.lockById(quizId));
        requireValidUser(userId);
        List<QuizQuestion> questions = loadQuestions(quizId);
        if (questions.isEmpty()) {
            throw new BizException(409, "测验暂无题目");
        }
        Map<Long, List<String>> selections = validateSubmission(request, questions);
        List<WrongQuestion> existingWrongs = wrongQuestionMapper.selectList(Wrappers.<WrongQuestion>lambdaQuery()
                .eq(WrongQuestion::getUserId, userId)
                .in(WrongQuestion::getQuestionId, questions.stream().map(QuizQuestion::getId).toList()));
        Map<Long, WrongQuestion> wrongByQuestion = existingWrongs.stream()
                .collect(Collectors.toMap(WrongQuestion::getQuestionId, Function.identity()));

        int correctCount = 0;
        for (QuizQuestion question : questions) {
            if (isCorrect(question, selections.get(question.getId()))) {
                correctCount++;
            }
        }
        BigDecimal score = BigDecimal.valueOf(correctCount * 100L)
                .divide(BigDecimal.valueOf(questions.size()), 2, RoundingMode.HALF_UP);
        LocalDateTime now = LocalDateTime.now();
        QuizAttempt attempt = new QuizAttempt();
        attempt.setQuizId(quizId);
        attempt.setUserId(userId);
        attempt.setScore(score);
        attempt.setCorrectCount(correctCount);
        attempt.setQuestionCount(questions.size());
        attempt.setPassed(score.compareTo(BigDecimal.valueOf(quiz.getPassScore())) >= 0);
        attempt.setSubmittedAt(now);
        attemptMapper.insert(attempt);

        List<QuizAttemptAnswer> attemptAnswers = new ArrayList<>();
        for (QuizQuestion question : questions) {
            List<String> selected = selections.get(question.getId());
            boolean correct = isCorrect(question, selected);
            QuizAttemptAnswer answer = new QuizAttemptAnswer();
            answer.setAttemptId(attempt.getId());
            answer.setQuestionId(question.getId());
            answer.setSelectedOptionsJson(writeJson(selected));
            answer.setIsCorrect(correct);
            answer.setCreatedAt(now);
            answerMapper.insert(answer);
            attemptAnswers.add(answer);
            updateWrongQuestion(userId, quiz.getCourseId(), question, correct,
                    wrongByQuestion.get(question.getId()), now);
        }
        return toAttemptResultVO(attempt, quiz.getPassScore(), questions, attemptAnswers);
    }

    @Override
    public List<QuizAttemptResultVO> myAttempts(Long quizId, Long userId) {
        CourseQuiz quiz = requirePublicQuiz(quizMapper.selectById(quizId));
        List<QuizQuestion> questions = loadQuestions(quizId);
        List<QuizAttempt> attempts = attemptMapper.selectList(Wrappers.<QuizAttempt>lambdaQuery()
                .eq(QuizAttempt::getQuizId, quizId)
                .eq(QuizAttempt::getUserId, userId)
                .orderByDesc(QuizAttempt::getSubmittedAt)
                .orderByDesc(QuizAttempt::getId));
        if (attempts.isEmpty()) {
            return List.of();
        }
        Map<Long, List<QuizAttemptAnswer>> answersByAttempt = answerMapper.selectList(
                        Wrappers.<QuizAttemptAnswer>lambdaQuery().in(QuizAttemptAnswer::getAttemptId,
                                attempts.stream().map(QuizAttempt::getId).toList())).stream()
                .collect(Collectors.groupingBy(QuizAttemptAnswer::getAttemptId));
        return attempts.stream().map(attempt -> toAttemptResultVO(attempt, quiz.getPassScore(), questions,
                answersByAttempt.getOrDefault(attempt.getId(), List.of()))).toList();
    }

    @Override
    public List<WrongQuestionVO> myWrongQuestions(Long userId, Long courseId) {
        List<WrongQuestion> wrongQuestions = wrongQuestionMapper.selectList(Wrappers.<WrongQuestion>lambdaQuery()
                .eq(WrongQuestion::getUserId, userId)
                .eq(courseId != null, WrongQuestion::getCourseId, courseId)
                .orderByDesc(WrongQuestion::getUpdatedAt)
                .orderByDesc(WrongQuestion::getId));
        if (wrongQuestions.isEmpty()) {
            return List.of();
        }
        Map<Long, QuizQuestion> questions = questionMapper.selectBatchIds(wrongQuestions.stream()
                        .map(WrongQuestion::getQuestionId).distinct().toList()).stream()
                .collect(Collectors.toMap(QuizQuestion::getId, Function.identity()));
        return wrongQuestions.stream().map(wrong -> toWrongQuestionVO(wrong, questions.get(wrong.getQuestionId())))
                .toList();
    }

    @Override
    @Transactional
    public WrongQuestionRetryVO retryWrongQuestion(Long wrongId, Long userId, WrongQuestionRetryRequest request) {
        requireValidUser(userId);
        WrongQuestion wrong = wrongQuestionMapper.selectById(wrongId);
        if (wrong == null || !Objects.equals(wrong.getUserId(), userId)) {
            throw new BizException(404, "错题记录不存在");
        }
        if (MASTERED.equals(wrong.getStatus())) {
            throw new BizException(409, "该错题已掌握，不能重复重试");
        }
        QuizQuestion question = questionMapper.selectById(wrong.getQuestionId());
        if (question == null) {
            throw new BizException(404, "错题对应的题目不存在");
        }
        requirePublicQuiz(quizMapper.selectById(wrong.getQuizId()));
        List<String> selected = normalizeSelectedOptions(question, request == null ? null : request.selectedOptions());
        boolean correct = isCorrect(question, selected);
        LocalDateTime now = LocalDateTime.now();
        wrong.setRetryCount(wrong.getRetryCount() + 1);
        wrong.setUpdatedAt(now);
        if (correct) {
            wrong.setStatus(MASTERED);
            wrong.setMasteredAt(now);
        } else {
            wrong.setWrongCount(wrong.getWrongCount() + 1);
            wrong.setLastWrongAt(now);
            wrong.setStatus(ACTIVE);
            wrong.setMasteredAt(null);
        }
        wrongQuestionMapper.updateById(wrong);
        return new WrongQuestionRetryVO(wrong.getId(), question.getId(), correct, wrong.getStatus(),
                wrong.getWrongCount(), wrong.getRetryCount(), readJson(question.getCorrectOptionsJson()),
                question.getExplanation(), wrong.getMasteredAt());
    }

    private void updateWrongQuestion(Long userId, Long courseId, QuizQuestion question, boolean correct,
                                     WrongQuestion wrong, LocalDateTime now) {
        if (wrong == null) {
            if (correct) {
                return;
            }
            wrong = new WrongQuestion();
            wrong.setUserId(userId);
            wrong.setCourseId(courseId);
            wrong.setQuizId(question.getQuizId());
            wrong.setQuestionId(question.getId());
            wrong.setStatus(ACTIVE);
            wrong.setWrongCount(1);
            wrong.setRetryCount(0);
            wrong.setLastWrongAt(now);
            wrong.setCreatedAt(now);
            wrong.setUpdatedAt(now);
            wrongQuestionMapper.insert(wrong);
            return;
        }
        if (!correct) {
            wrong.setWrongCount(wrong.getWrongCount() + 1);
            wrong.setLastWrongAt(now);
            wrong.setUpdatedAt(now);
            wrongQuestionMapper.updateById(wrong);
        } else if (ACTIVE.equals(wrong.getStatus())) {
            wrong.setStatus(MASTERED);
            wrong.setMasteredAt(now);
            wrong.setUpdatedAt(now);
            wrongQuestionMapper.updateById(wrong);
        }
    }

    private Map<Long, List<String>> validateSubmission(QuizAttemptRequest request, List<QuizQuestion> questions) {
        if (request == null || request.answers() == null) {
            throw new BizException(400, "作答列表不能为空");
        }
        if (request.answers().size() > 50) {
            throw new BizException(400, "作答数量不能超过50题");
        }
        Map<Long, QuizQuestion> questionById = questions.stream()
                .collect(Collectors.toMap(QuizQuestion::getId, Function.identity()));
        Map<Long, List<String>> selections = new HashMap<>();
        for (QuizAnswerRequest answer : request.answers()) {
            if (answer == null || answer.questionId() == null) {
                throw new BizException(400, "题目ID不能为空");
            }
            QuizQuestion question = questionById.get(answer.questionId());
            if (question == null) {
                throw new BizException(400, "作答包含不属于当前测验的题目");
            }
            if (selections.containsKey(answer.questionId())) {
                throw new BizException(400, "同一题目只能作答一次");
            }
            selections.put(answer.questionId(), normalizeSelectedOptions(question, answer.selectedOptions()));
        }
        for (QuizQuestion question : questions) {
            selections.putIfAbsent(question.getId(), List.of());
        }
        return selections;
    }

    private List<String> normalizeSelectedOptions(QuizQuestion question, List<String> rawSelected) {
        List<String> raw = rawSelected == null ? List.of() : rawSelected;
        if (raw.size() > 8) {
            throw new BizException(400, "选中选项数量无效");
        }
        if (!"MULTIPLE".equals(question.getQuestionType()) && raw.size() > 1) {
            throw new BizException(400, "单选题或判断题只能选择一个选项");
        }
        Set<String> validOptions = new HashSet<>(readJson(question.getOptionsJson()));
        Set<String> seen = new HashSet<>();
        List<String> selected = new ArrayList<>();
        for (String option : raw) {
            if (option == null || option.isBlank()) {
                throw new BizException(400, "选中选项不能为空");
            }
            String normalized = option.trim();
            if (!seen.add(normalized)) {
                throw new BizException(400, "同一题不能重复选择相同选项");
            }
            if (!validOptions.contains(normalized)) {
                throw new BizException(400, "所选选项不属于该题目");
            }
            selected.add(normalized);
        }
        return List.copyOf(selected);
    }

    private boolean isCorrect(QuizQuestion question, List<String> selected) {
        if (selected == null || selected.isEmpty()) {
            return false;
        }
        if ("MULTIPLE".equals(question.getQuestionType())) {
            return new HashSet<>(readJson(question.getCorrectOptionsJson())).equals(new HashSet<>(selected));
        }
        return selected.size() == 1 && readJson(question.getCorrectOptionsJson()).equals(selected);
    }

    private QuizData normalizeQuiz(CourseQuizUpsertRequest request) {
        if (request == null) {
            throw new BizException(400, "请求内容不能为空");
        }
        String title = requiredText(request.title(), "请填写测验标题", 100, "测验标题不能超过100字");
        if (request.passScore() == null || request.passScore() < 0 || request.passScore() > 100) {
            throw new BizException(400, "及格分数应在0至100之间");
        }
        if (!"DRAFT".equals(request.status()) && !PUBLISHED.equals(request.status())) {
            throw new BizException(400, "测验状态无效");
        }
        if (request.questions() == null || request.questions().isEmpty() || request.questions().size() > 50) {
            throw new BizException(400, "测验题目数量应为1至50题");
        }
        List<QuestionData> questions = request.questions().stream().map(this::normalizeQuestion).toList();
        return new QuizData(title, request.passScore(), request.status(), questions);
    }

    private QuestionData normalizeQuestion(QuizQuestionRequest request) {
        if (request == null || request.questionType() == null || !QUESTION_TYPES.contains(request.questionType())) {
            throw new BizException(400, "题目类型无效");
        }
        String stem = requiredText(request.stem(), "请填写题干", 1000, "题干不能超过1000字");
        if (request.options() == null || request.options().size() < 2 || request.options().size() > 8) {
            throw new BizException(400, "每题应配置2至8个选项");
        }
        List<String> options = new ArrayList<>();
        Set<String> uniqueOptions = new HashSet<>();
        for (String option : request.options()) {
            String normalized = requiredText(option, "选项内容不能为空", 200, "选项内容不能超过200字");
            if (!uniqueOptions.add(normalized)) {
                throw new BizException(400, "同一题的选项不能重复");
            }
            options.add(normalized);
        }
        if ("TRUE_FALSE".equals(request.questionType()) && options.size() != 2) {
            throw new BizException(400, "判断题必须且只能有两个选项");
        }
        if (request.correctOptions() == null || request.correctOptions().isEmpty()) {
            throw new BizException(400, "请配置正确答案");
        }
        Set<String> correctSet = new HashSet<>();
        for (String option : request.correctOptions()) {
            String normalized = requiredText(option, "正确答案不能为空", 200, "选项内容不能超过200字");
            if (!options.contains(normalized)) {
                throw new BizException(400, "正确答案必须属于题目选项");
            }
            if (!correctSet.add(normalized)) {
                throw new BizException(400, "正确答案不能重复");
            }
        }
        if (!"MULTIPLE".equals(request.questionType()) && correctSet.size() != 1) {
            throw new BizException(400, "单选题或判断题只能有一个正确答案");
        }
        List<String> correctOptions = options.stream().filter(correctSet::contains).toList();
        String explanation = optionalText(request.explanation(), 2000, "题目解析不能超过2000字");
        return new QuestionData(request.id(), request.questionType(), stem, List.copyOf(options),
                correctOptions, explanation);
    }

    private void validateFrozenQuestions(List<QuizQuestion> existing, List<QuestionData> requested) {
        if (existing.size() != requested.size()) {
            throw frozenQuestionConflict();
        }
        for (int i = 0; i < existing.size(); i++) {
            QuizQuestion old = existing.get(i);
            QuestionData next = requested.get(i);
            boolean unchanged = Objects.equals(old.getId(), next.id())
                    && Objects.equals(old.getSeq(), i + 1)
                    && Objects.equals(old.getQuestionType(), next.questionType())
                    && Objects.equals(old.getStem(), next.stem())
                    && readJson(old.getOptionsJson()).equals(next.options())
                    && readJson(old.getCorrectOptionsJson()).equals(next.correctOptions());
            if (!unchanged) {
                throw frozenQuestionConflict();
            }
        }
    }

    private BizException frozenQuestionConflict() {
        return new BizException(409, "已有作答记录，不能修改题目ID、顺序、类型、题干、选项或正确答案");
    }

    private void validateQuestionIds(List<QuizQuestion> existing, List<QuestionData> requested) {
        Set<Long> existingIds = existing.stream().map(QuizQuestion::getId).collect(Collectors.toSet());
        Set<Long> requestedIds = new HashSet<>();
        for (QuestionData question : requested) {
            if (question.id() == null) {
                continue;
            }
            if (!existingIds.contains(question.id())) {
                throw new BizException(400, "题目不属于当前测验");
            }
            if (!requestedIds.add(question.id())) {
                throw new BizException(400, "题目ID不能重复");
            }
        }
    }

    private void applyQuiz(CourseQuiz quiz, QuizData data) {
        quiz.setTitle(data.title());
        quiz.setPassScore(data.passScore());
        quiz.setStatus(data.status());
    }

    private void applyQuestion(QuizQuestion question, Long quizId, QuestionData data, int seq) {
        question.setQuizId(quizId);
        question.setQuestionType(data.questionType());
        question.setStem(data.stem());
        question.setOptionsJson(writeJson(data.options()));
        question.setCorrectOptionsJson(writeJson(data.correctOptions()));
        question.setExplanation(data.explanation());
        question.setSeq(seq);
    }

    private Course requireManagedCourse(Long courseId, CurrentUser user) {
        if (user == null || !("ADMIN".equals(user.role()) || "MASTER".equals(user.role()))) {
            throw new BizException(403, "需要传承人或管理员权限");
        }
        Course course = courseMapper.selectById(courseId);
        if (course == null) {
            throw new BizException(404, "课程不存在");
        }
        if ("MASTER".equals(user.role()) && !Objects.equals(course.getTeacherId(), user.id())) {
            throw new BizException(403, "传承人只能管理自己课程的测验");
        }
        return course;
    }

    private Course requirePublishedCourse(Long courseId) {
        Course course = courseMapper.selectById(courseId);
        if (course == null || !PUBLISHED.equals(course.getStatus())) {
            throw new BizException(404, "课程不存在或未发布");
        }
        return course;
    }

    private CourseQuiz requirePublicQuiz(CourseQuiz quiz) {
        if (quiz == null || !PUBLISHED.equals(quiz.getStatus())) {
            throw new BizException(404, "测验不存在或未发布");
        }
        requirePublishedCourse(quiz.getCourseId());
        return quiz;
    }

    private void requireValidUser(Long userId) {
        if (userMapper.lockById(userId) == null) {
            throw new BizException(401, "登录状态无效，请重新登录");
        }
    }

    private CourseQuiz findQuizByCourse(Long courseId) {
        return quizMapper.selectOne(Wrappers.<CourseQuiz>lambdaQuery()
                .eq(CourseQuiz::getCourseId, courseId).last("LIMIT 1"));
    }

    private List<QuizQuestion> loadQuestions(Long quizId) {
        return questionMapper.selectList(Wrappers.<QuizQuestion>lambdaQuery()
                .eq(QuizQuestion::getQuizId, quizId)
                .orderByAsc(QuizQuestion::getSeq)
                .orderByAsc(QuizQuestion::getId));
    }

    private CourseQuizVO toManagedVO(CourseQuiz quiz, List<QuizQuestion> questions) {
        List<QuizQuestionVO> questionVOs = questions.stream().map(question -> new QuizQuestionVO(
                question.getId(), question.getQuestionType(), question.getStem(), readJson(question.getOptionsJson()),
                readJson(question.getCorrectOptionsJson()), question.getExplanation(), question.getSeq())).toList();
        return new CourseQuizVO(quiz.getId(), quiz.getCourseId(), quiz.getTitle(), quiz.getPassScore(),
                quiz.getStatus(), questionVOs, quiz.getCreatedAt(), quiz.getUpdatedAt());
    }

    private PublicCourseQuizVO toPublicVO(CourseQuiz quiz, List<QuizQuestion> questions) {
        List<PublicQuizQuestionVO> questionVOs = questions.stream().map(question -> new PublicQuizQuestionVO(
                question.getId(), question.getQuestionType(), question.getStem(),
                readJson(question.getOptionsJson()), question.getSeq())).toList();
        return new PublicCourseQuizVO(quiz.getId(), quiz.getCourseId(), quiz.getTitle(), quiz.getPassScore(), questionVOs);
    }

    private QuizAttemptResultVO toAttemptResultVO(QuizAttempt attempt, Integer passScore,
                                                  List<QuizQuestion> questions, List<QuizAttemptAnswer> answers) {
        Map<Long, QuizAttemptAnswer> answerByQuestion = answers.stream()
                .collect(Collectors.toMap(QuizAttemptAnswer::getQuestionId, Function.identity()));
        List<QuizAttemptAnswerVO> answerVOs = new ArrayList<>();
        for (QuizQuestion question : questions) {
            QuizAttemptAnswer answer = answerByQuestion.get(question.getId());
            if (answer == null) {
                continue;
            }
            answerVOs.add(new QuizAttemptAnswerVO(question.getId(), question.getQuestionType(), question.getStem(),
                    readJson(question.getOptionsJson()), readJson(answer.getSelectedOptionsJson()),
                    readJson(question.getCorrectOptionsJson()), question.getExplanation(), question.getSeq(),
                    answer.getIsCorrect()));
        }
        return new QuizAttemptResultVO(attempt.getId(), attempt.getQuizId(), attempt.getScore(),
                attempt.getCorrectCount(), attempt.getQuestionCount(), passScore, attempt.getPassed(),
                attempt.getSubmittedAt(), answerVOs);
    }

    private WrongQuestionVO toWrongQuestionVO(WrongQuestion wrong, QuizQuestion question) {
        if (question == null) {
            throw new BizException(404, "错题对应的题目不存在");
        }
        return new WrongQuestionVO(wrong.getId(), wrong.getCourseId(), wrong.getQuizId(), question.getId(),
                question.getQuestionType(), question.getStem(), readJson(question.getOptionsJson()),
                readJson(question.getCorrectOptionsJson()), question.getExplanation(), wrong.getStatus(),
                wrong.getWrongCount(), wrong.getRetryCount(), wrong.getLastWrongAt(), wrong.getMasteredAt(),
                wrong.getCreatedAt(), wrong.getUpdatedAt());
    }

    private BigDecimal averageScore(List<QuizAttempt> attempts) {
        if (attempts.isEmpty()) {
            return BigDecimal.ZERO.setScale(2);
        }
        BigDecimal total = attempts.stream().map(QuizAttempt::getScore).reduce(BigDecimal.ZERO, BigDecimal::add);
        return total.divide(BigDecimal.valueOf(attempts.size()), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal percentage(long numerator, long denominator) {
        if (denominator == 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return BigDecimal.valueOf(numerator * 100L)
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
    }

    private String requiredText(String value, String emptyMessage, int maxLength, String lengthMessage) {
        if (value == null || value.isBlank()) {
            throw new BizException(400, emptyMessage);
        }
        String normalized = value.trim();
        if (normalized.length() > maxLength) {
            throw new BizException(400, lengthMessage);
        }
        return normalized;
    }

    private String optionalText(String value, int maxLength, String lengthMessage) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.length() > maxLength) {
            throw new BizException(400, lengthMessage);
        }
        return normalized;
    }

    private String writeJson(List<String> values) {
        try {
            return objectMapper.writeValueAsString(values);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("题目选项序列化失败", ex);
        }
    }

    private List<String> readJson(String json) {
        try {
            List<String> values = objectMapper.readValue(json, STRING_LIST);
            return values == null ? List.of() : List.copyOf(values);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("题目选项数据无效", ex);
        }
    }

    private record QuizData(String title, Integer passScore, String status, List<QuestionData> questions) {
    }

    private record QuestionData(Long id, String questionType, String stem, List<String> options,
                                List<String> correctOptions, String explanation) {
    }
}
