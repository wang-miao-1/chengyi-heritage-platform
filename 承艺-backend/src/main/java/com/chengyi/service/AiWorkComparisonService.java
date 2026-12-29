package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.dto.AiWorkComparisonVO;
import com.chengyi.entity.AiTask;
import com.chengyi.entity.Work;
import com.chengyi.mapper.AiTaskMapper;
import com.chengyi.mapper.WorkMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
public class AiWorkComparisonService {
    private final WorkMapper workMapper;
    private final AiTaskMapper taskMapper;
    private final AiReviewResultParser resultParser;

    public AiWorkComparisonService(WorkMapper workMapper, AiTaskMapper taskMapper,
                                   AiReviewResultParser resultParser) {
        this.workMapper = workMapper;
        this.taskMapper = taskMapper;
        this.resultParser = resultParser;
    }

    public AiWorkComparisonVO compare(Long userId, Long baseWorkId, Long targetWorkId) {
        if (Objects.equals(baseWorkId, targetWorkId)) {
            throw new BizException(400, "请选择两个不同的作品版本");
        }
        Work base = ownedWork(userId, baseWorkId);
        Work target = ownedWork(userId, targetWorkId);
        Set<Long> workIds = Set.of(baseWorkId, targetWorkId);
        List<AiTask> tasks = taskMapper.selectList(Wrappers.<AiTask>lambdaQuery()
                .eq(AiTask::getUserId, userId)
                .in(AiTask::getWorkId, workIds)
                .eq(AiTask::getTaskType, "REVIEW")
                .eq(AiTask::getStatus, AiTaskManager.SUCCESS)
                .isNotNull(AiTask::getResultJson)
                .orderByDesc(AiTask::getId)).stream()
                .filter(task -> userId.equals(task.getUserId()) && workIds.contains(task.getWorkId()))
                .toList();
        AiTask baseTask = latestTask(tasks, baseWorkId);
        AiTask targetTask = latestTask(tasks, targetWorkId);
        AiWorkComparisonVO.Version baseVersion = version(base, baseTask);
        AiWorkComparisonVO.Version targetVersion = version(target, targetTask);
        AiWorkComparisonVO.Scores from = baseVersion.scores();
        AiWorkComparisonVO.Scores to = targetVersion.scores();
        AiWorkComparisonVO.ScoreDelta delta = new AiWorkComparisonVO.ScoreDelta(
                to.composition() - from.composition(), to.linework() - from.linework(),
                to.craft() - from.craft(), to.completeness() - from.completeness(),
                to.totalScore() - from.totalScore());
        List<String> improved = new ArrayList<>();
        List<String> regressed = new ArrayList<>();
        classify("composition", delta.composition(), improved, regressed);
        classify("linework", delta.linework(), improved, regressed);
        classify("craft", delta.craft(), improved, regressed);
        classify("completeness", delta.completeness(), improved, regressed);
        return new AiWorkComparisonVO(baseVersion, targetVersion, delta,
                List.copyOf(improved), List.copyOf(regressed));
    }

    private Work ownedWork(Long userId, Long workId) {
        Work work = workMapper.selectById(workId);
        if (work == null) {
            throw new BizException(404, "作品不存在");
        }
        if (!userId.equals(work.getUserId())) {
            throw new BizException(403, "只能对比自己的作品");
        }
        return work;
    }

    private AiTask latestTask(List<AiTask> tasks, Long workId) {
        return tasks.stream().filter(task -> workId.equals(task.getWorkId())).findFirst()
                .orElseThrow(() -> new BizException(409, "两个作品都需要有成功的 AI 点评任务"));
    }

    private AiWorkComparisonVO.Version version(Work work, AiTask task) {
        AiReviewResultParser.ParsedReview parsed = resultParser.parse(task.getResultJson())
                .orElseThrow(() -> new BizException(409, "作品的 AI 点评结果缺失或无法解析"));
        return new AiWorkComparisonVO.Version(work.getId(), work.getTitle(), task.getId(),
                new AiWorkComparisonVO.Scores(parsed.composition(), parsed.linework(), parsed.craft(),
                        parsed.completeness(), parsed.totalScore()), task.getFinishedAt());
    }

    private void classify(String dimension, int delta, List<String> improved, List<String> regressed) {
        if (delta > 0) {
            improved.add(dimension);
        } else if (delta < 0) {
            regressed.add(dimension);
        }
    }
}
