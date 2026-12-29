package com.chengyi.ai;

import java.util.List;

/**
 * ReviewResult —— 结构化点评结果
 * 四维分值上限：构图 25、线条/刀法 25、工艺特征 30、完成度 20，合计 100
 *
 * isCraftWork 是“相关性闸门”：图片主体不是该门类作品时，后端会强制压分，
 * 避免出现“苹果也能拿 82 分”这种不合理结果。
 */
public record ReviewResult(
        int score,
        Dimension dimensions,
        String craftType,
        double confidence,
        boolean isCraftWork,
        int matchScore,
        String invalidReason,
        List<Issue> issues,
        List<String> suggestions
) {

    public record Dimension(int composition, int linework, int craft, int completeness) {
        public int sum() {
            return composition + linework + craft + completeness;
        }
    }

    public record Issue(String region, String problem, String suggestion) {
    }
}
