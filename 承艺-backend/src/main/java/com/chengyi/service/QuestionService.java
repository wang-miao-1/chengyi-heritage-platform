package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.dto.AnswerVO;
import com.chengyi.dto.CreateAnswerRequest;
import com.chengyi.dto.CreateQuestionRequest;
import com.chengyi.dto.QuestionVO;
import com.chengyi.entity.Answer;
import com.chengyi.entity.Question;
import com.chengyi.entity.User;
import com.chengyi.mapper.AnswerMapper;
import com.chengyi.mapper.QuestionMapper;
import com.chengyi.mapper.UserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 问答社区服务
 */
@Service
public class QuestionService {

    private static final Set<String> CATEGORIES = Set.of("GENERAL", "TECHNIQUE", "MATERIAL", "HISTORY", "MASTER");
    private static final Set<String> STATUSES = Set.of("OPEN", "RESOLVED", "CLOSED");

    private final QuestionMapper questionMapper;
    private final AnswerMapper answerMapper;
    private final UserMapper userMapper;
    private final PointsService pointsService;

    public QuestionService(QuestionMapper questionMapper, AnswerMapper answerMapper,
                           UserMapper userMapper, PointsService pointsService) {
        this.questionMapper = questionMapper;
        this.answerMapper = answerMapper;
        this.userMapper = userMapper;
        this.pointsService = pointsService;
    }

    @Transactional
    public QuestionVO create(Long userId, CreateQuestionRequest request) {
        String title = request.title() == null ? "" : request.title().trim();
        if (title.isEmpty() || title.length() > 200) {
            throw new BizException(400, "标题须为 1~200 字");
        }
        String content = request.content() == null ? "" : request.content().trim();
        if (content.isEmpty()) {
            throw new BizException(400, "问题内容不能为空");
        }
        String category = normalizeCategory(request.category());

        Question q = new Question();
        q.setUserId(userId);
        q.setTitle(title);
        q.setContent(content);
        q.setCategory(category);
        q.setStatus("OPEN");
        q.setViewCount(0);
        q.setAnswerCount(0);
        q.setLikeCount(0);
        q.setCreatedAt(LocalDateTime.now());
        q.setUpdatedAt(LocalDateTime.now());
        questionMapper.insert(q);

        pointsService.addPoints(userId, 10, "提出问题", "QUESTION", q.getId());
        pointsService.grantBadge(userId, "FIRST_QUESTION");
        return toVO(q);
    }

    /** 公开问题列表，按更新时间倒序 */
    public List<QuestionVO> list(String category, String status, String keyword) {
        String cat = category == null || category.isBlank() ? null : normalizeCategory(category);
        String st = status == null || status.isBlank() ? null : status.trim().toUpperCase();
        if (st != null && !STATUSES.contains(st)) {
            throw new BizException(400, "状态无效");
        }
        String kw = keyword == null ? "" : keyword.trim();

        List<Question> questions = questionMapper.selectList(Wrappers.<Question>lambdaQuery()
                .eq(cat != null, Question::getCategory, cat)
                .eq(st != null, Question::getStatus, st)
                .and(kw.length() > 0, w -> w.like(Question::getTitle, kw).or().like(Question::getContent, kw))
                .orderByDesc(Question::getId));
        return questions.stream().map(this::toVO).toList();
    }

    @Transactional
    public QuestionVO detail(Long questionId) {
        Question q = questionMapper.selectById(questionId);
        if (q == null) {
            throw new BizException(404, "问题不存在");
        }
        questionMapper.update(null, Wrappers.<Question>lambdaUpdate()
                .eq(Question::getId, questionId)
                .setSql("view_count = view_count + 1"));
        q.setViewCount(q.getViewCount() + 1);
        return toVO(q);
    }

    @Transactional
    public AnswerVO answer(Long userId, Long questionId, CreateAnswerRequest request) {
        Question q = questionMapper.selectById(questionId);
        if (q == null) {
            throw new BizException(404, "问题不存在");
        }
        if ("CLOSED".equals(q.getStatus())) {
            throw new BizException(400, "该问题已关闭，无法回答");
        }
        String content = request.content() == null ? "" : request.content().trim();
        if (content.isEmpty()) {
            throw new BizException(400, "回答内容不能为空");
        }

        Answer a = new Answer();
        a.setQuestionId(questionId);
        a.setUserId(userId);
        a.setContent(content);
        a.setIsAccepted(0);
        a.setLikeCount(0);
        a.setCreatedAt(LocalDateTime.now());
        a.setUpdatedAt(LocalDateTime.now());
        answerMapper.insert(a);

        questionMapper.update(null, Wrappers.<Question>lambdaUpdate()
                .eq(Question::getId, questionId)
                .setSql("answer_count = answer_count + 1"));

        pointsService.addPoints(userId, 5, "回答问题", "ANSWER", a.getId());
        pointsService.grantBadge(userId, "FIRST_ANSWER");
        return answerToVO(a);
    }

    public List<AnswerVO> answers(Long questionId) {
        List<Answer> answers = answerMapper.selectList(Wrappers.<Answer>lambdaQuery()
                .eq(Answer::getQuestionId, questionId)
                .orderByDesc(Answer::getIsAccepted)
                .orderByDesc(Answer::getLikeCount)
                .orderByAsc(Answer::getId));
        return answers.stream().map(this::answerToVO).toList();
    }

    /** 提问者采纳回答 */
    @Transactional
    public AnswerVO accept(Long userId, Long answerId) {
        Answer a = answerMapper.selectById(answerId);
        if (a == null) {
            throw new BizException(404, "回答不存在");
        }
        Question q = questionMapper.selectById(a.getQuestionId());
        if (q == null || !q.getUserId().equals(userId)) {
            throw new BizException(403, "只有提问者可以采纳回答");
        }
        if (a.getIsAccepted() != null && a.getIsAccepted() == 1) {
            throw new BizException(400, "该回答已被采纳");
        }
        // 取消同一问题下其他已采纳回答
        answerMapper.update(null, Wrappers.<Answer>lambdaUpdate()
                .eq(Answer::getQuestionId, a.getQuestionId())
                .eq(Answer::getIsAccepted, 1)
                .set(Answer::getIsAccepted, 0));
        answerMapper.update(null, Wrappers.<Answer>lambdaUpdate()
                .eq(Answer::getId, answerId)
                .set(Answer::getIsAccepted, 1));
        a.setIsAccepted(1);

        questionMapper.update(null, Wrappers.<Question>lambdaUpdate()
                .eq(Question::getId, a.getQuestionId())
                .set(Question::getStatus, "RESOLVED"));

        pointsService.addPoints(a.getUserId(), 20, "回答被采纳", "ANSWER", a.getId());
        return answerToVO(a);
    }

    /** 我的问题列表 */
    public List<QuestionVO> myQuestions(Long userId) {
        return questionMapper.selectList(Wrappers.<Question>lambdaQuery()
                        .eq(Question::getUserId, userId)
                        .orderByDesc(Question::getId))
                .stream().map(this::toVO).toList();
    }

    private String normalizeCategory(String category) {
        if (category == null || category.isBlank()) {
            return "GENERAL";
        }
        String cat = category.trim().toUpperCase();
        if (!CATEGORIES.contains(cat)) {
            throw new BizException(400, "问题分类无效");
        }
        return cat;
    }

    private QuestionVO toVO(Question q) {
        User u = userMapper.selectById(q.getUserId());
        return new QuestionVO(q.getId(), q.getUserId(),
                u == null ? "未知用户" : u.getNickname(),
                u == null ? null : u.getAvatarUrl(),
                q.getTitle(), q.getContent(), q.getCategory(), q.getStatus(),
                q.getViewCount() == null ? 0 : q.getViewCount(),
                q.getAnswerCount() == null ? 0 : q.getAnswerCount(),
                q.getLikeCount() == null ? 0 : q.getLikeCount(),
                q.getCreatedAt());
    }

    private AnswerVO answerToVO(Answer a) {
        User u = userMapper.selectById(a.getUserId());
        return new AnswerVO(a.getId(), a.getQuestionId(), a.getUserId(),
                u == null ? "未知用户" : u.getNickname(),
                u == null ? null : u.getAvatarUrl(),
                a.getContent(),
                a.getIsAccepted() != null && a.getIsAccepted() == 1,
                a.getLikeCount() == null ? 0 : a.getLikeCount(),
                a.getCreatedAt());
    }
}
