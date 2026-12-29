package com.chengyi.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AiWorkComparisonVO(
        Version base,
        Version target,
        ScoreDelta delta,
        List<String> improvedDimensions,
        List<String> regressedDimensions
) {
    public record Version(Long workId, String workTitle, Long taskId, Scores scores,
                          LocalDateTime finishedAt) {
    }

    public record Scores(int composition, int linework, int craft, int completeness, int totalScore) {
    }

    /** 所有差值均为目标作品减基准作品。 */
    public record ScoreDelta(int composition, int linework, int craft, int completeness, int totalScore) {
    }
}
