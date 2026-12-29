package com.chengyi.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * ResultValidator —— 校验并解析模型输出
 * 模型返回非法 JSON、字段缺失或分数越界时抛 AiException，由上层降级处理
 */
@Component
public class ResultValidator {

    private static final int MAX_COMPOSITION = 25;
    private static final int MAX_LINEWORK = 25;
    private static final int MAX_CRAFT = 30;
    private static final int MAX_COMPLETENESS = 20;

    private final ObjectMapper mapper;

    public ResultValidator(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public ReviewResult parse(String raw, String expectedCraft) {
        JsonNode root;
        try {
            root = mapper.readTree(extractJson(raw));
        } catch (AiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiException("模型返回不是合法 JSON", ex);
        }
        if (!root.hasNonNull("score") || !root.hasNonNull("dimensions")) {
            throw new AiException("模型输出缺少 score 或 dimensions");
        }

        JsonNode d = root.get("dimensions");
        int composition = readInt(d, "composition");
        int linework = readInt(d, "linework");
        int craft = readInt(d, "craft");
        int completeness = readInt(d, "completeness");

        if (composition < 0 || composition > MAX_COMPOSITION
                || linework < 0 || linework > MAX_LINEWORK
                || craft < 0 || craft > MAX_CRAFT
                || completeness < 0 || completeness > MAX_COMPLETENESS) {
            throw new AiException("模型分项越界");
        }

        boolean isCraftWork = root.path("isCraftWork").asBoolean(true);
        int matchScore = root.path("matchScore").asInt(80);
        String invalidReason = root.path("invalidReason").asText("");
        double confidence = root.path("confidence").asDouble(0.5);
        String craftType = root.path("craftType").asText("无法判断");

        // 第二道保险：模型自称是作品、但门类与所选档案不符（或判为无法判断）时同样压分
        boolean craftMismatch = expectedCraft != null && !expectedCraft.isBlank()
                && !"传统手工艺".equals(expectedCraft)
                && (craftType.contains("无法判断") || !craftType.contains(expectedCraft));
        boolean invalid = !isCraftWork || craftMismatch;

        // 相关性闸门：主体不对就强制压分，不依赖模型自觉遵守提示词
        if (invalid) {
            // 四项上限合计必须严格小于 40，不能用四个 10 得到边界分 40。
            composition = Math.min(composition, 9);
            linework = Math.min(linework, 10);
            craft = Math.min(craft, 10);
            completeness = Math.min(completeness, 10);
            matchScore = Math.min(matchScore, 20);
            confidence = Math.min(confidence, 0.5);
            if (craftType.isBlank() || "无法判断".equals(craftType)) {
                craftType = "非本门类作品";
            }
            if (invalidReason.isBlank()) {
                invalidReason = "图片主体不是该门类的非遗作品，无法按工艺标准评分。";
            }
        }
        matchScore = Math.max(0, Math.min(100, matchScore));

        ReviewResult.Dimension dim = new ReviewResult.Dimension(composition, linework, craft, completeness);
        // 以分项之和为准，避免总分与分项矛盾
        int score = dim.sum();
        if (score < 0 || score > 100) {
            throw new AiException("模型总分越界");
        }

        List<ReviewResult.Issue> issues = new ArrayList<>();
        for (JsonNode n : root.path("issues")) {
            issues.add(new ReviewResult.Issue(
                    n.path("region").asText(""),
                    n.path("problem").asText(""),
                    n.path("suggestion").asText("")));
        }
        if (issues.isEmpty()) {
            if (!isCraftWork) {
                issues.add(new ReviewResult.Issue("整体",
                        "图片主体不是该门类的非遗作品", "请重新上传剪纸或刺绣的练习作品"));
            } else {
                throw new AiException("模型未给出问题点");
            }
        }

        List<String> suggestions = new ArrayList<>();
        for (JsonNode n : root.path("suggestions")) {
            String text = n.asText("");
            if (!text.isBlank()) {
                suggestions.add(text);
            }
        }

        return new ReviewResult(score, dim, craftType, confidence,
                !invalid, matchScore, invalidReason, issues, suggestions);
    }

    /** 去掉模型可能包裹的 Markdown 代码块，截取第一个 JSON 对象 */
    private String extractJson(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new AiException("模型返回为空");
        }
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new AiException("模型返回中找不到 JSON");
        }
        return raw.substring(start, end + 1);
    }

    private int readInt(JsonNode node, String field) {
        if (!node.hasNonNull(field)) {
            throw new AiException("模型输出缺少字段 " + field);
        }
        return node.get(field).asInt();
    }
}
