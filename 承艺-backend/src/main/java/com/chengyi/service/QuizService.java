package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.dto.HeritageQuizQuestionVO;
import com.chengyi.dto.QuizResultVO;
import com.chengyi.dto.QuizStatsVO;
import com.chengyi.dto.QuizSubmitRequest;
import com.chengyi.entity.HeritageQuizQuestion;
import com.chengyi.entity.HeritageQuizRecord;
import com.chengyi.mapper.HeritageQuizQuestionMapper;
import com.chengyi.mapper.HeritageQuizRecordMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * 非遗答题闯关服务：随机抽题、判定对错、首次答对奖励积分。
 */
@Service
public class QuizService {

    private static final Set<String> DIFFICULTIES = Set.of("EASY", "MEDIUM", "HARD");
    private static final int POINTS_PER_CORRECT = 2;

    private final HeritageQuizQuestionMapper questionMapper;
    private final HeritageQuizRecordMapper recordMapper;
    private final PointsService pointsService;

    public QuizService(HeritageQuizQuestionMapper questionMapper, HeritageQuizRecordMapper recordMapper,
                       PointsService pointsService) {
        this.questionMapper = questionMapper;
        this.recordMapper = recordMapper;
        this.pointsService = pointsService;
    }

    /** 随机抽取一组已发布题目（不含答案） */
    public List<HeritageQuizQuestionVO> randomQuestions(int limit, String category, String difficulty) {
        int size = Math.max(1, Math.min(limit, 20));
        String cat = category == null || category.isBlank() ? null : category.trim().toUpperCase();
        String diff = difficulty == null || difficulty.isBlank() ? null : difficulty.trim().toUpperCase();
        if (diff != null && !DIFFICULTIES.contains(diff)) {
            throw new BizException(400, "难度参数无效");
        }
        List<HeritageQuizQuestion> all = questionMapper.selectList(Wrappers.<HeritageQuizQuestion>lambdaQuery()
                .eq(HeritageQuizQuestion::getStatus, "PUBLISHED")
                .eq(cat != null, HeritageQuizQuestion::getCategory, cat)
                .eq(diff != null, HeritageQuizQuestion::getDifficulty, diff));
        Collections.shuffle(all);
        return all.stream().limit(size).map(this::toVO).toList();
    }

    @Transactional
    public QuizResultVO submit(Long userId, QuizSubmitRequest request) {
        HeritageQuizQuestion question = questionMapper.selectById(request.questionId());
        if (question == null || !"PUBLISHED".equals(question.getStatus())) {
            throw new BizException(404, "题目不存在");
        }
        boolean correct = question.getCorrectOption().equals(request.selectedOption());

        HeritageQuizRecord record = new HeritageQuizRecord();
        record.setUserId(userId);
        record.setQuestionId(question.getId());
        record.setSelectedOption(request.selectedOption());
        record.setIsCorrect(correct ? 1 : 0);
        record.setCreatedAt(LocalDateTime.now());
        recordMapper.insert(record);

        int earned = 0;
        if (correct && !answeredCorrectlyBefore(userId, question.getId())) {
            earned = POINTS_PER_CORRECT;
            pointsService.addPoints(userId, earned, "答题答对", "QUIZ", question.getId());
        }
        return new QuizResultVO(correct, question.getCorrectOption(),
                question.getExplanation(), earned);
    }

    public QuizStatsVO stats(Long userId) {
        List<HeritageQuizRecord> records = recordMapper.selectList(Wrappers.<HeritageQuizRecord>lambdaQuery()
                .eq(HeritageQuizRecord::getUserId, userId));
        long answered = records.size();
        long correct = records.stream().filter(r -> r.getIsCorrect() != null && r.getIsCorrect() == 1).count();
        int accuracy = answered == 0 ? 0 : (int) Math.round(correct * 100.0 / answered);
        Long total = questionMapper.selectCount(Wrappers.<HeritageQuizQuestion>lambdaQuery()
                .eq(HeritageQuizQuestion::getStatus, "PUBLISHED"));
        return new QuizStatsVO(answered, correct, accuracy, total == null ? 0 : total);
    }

    private boolean answeredCorrectlyBefore(Long userId, Long questionId) {
        return recordMapper.selectCount(Wrappers.<HeritageQuizRecord>lambdaQuery()
                .eq(HeritageQuizRecord::getUserId, userId)
                .eq(HeritageQuizRecord::getQuestionId, questionId)
                .eq(HeritageQuizRecord::getIsCorrect, 1)) > 0;
    }

    private HeritageQuizQuestionVO toVO(HeritageQuizQuestion q) {
        List<HeritageQuizQuestionVO.QuizOption> options = new ArrayList<>();
        options.add(new HeritageQuizQuestionVO.QuizOption("A", q.getOptionA()));
        options.add(new HeritageQuizQuestionVO.QuizOption("B", q.getOptionB()));
        options.add(new HeritageQuizQuestionVO.QuizOption("C", q.getOptionC()));
        options.add(new HeritageQuizQuestionVO.QuizOption("D", q.getOptionD()));
        return new HeritageQuizQuestionVO(q.getId(), q.getCategory(), q.getQuestion(), options, q.getDifficulty());
    }
}
