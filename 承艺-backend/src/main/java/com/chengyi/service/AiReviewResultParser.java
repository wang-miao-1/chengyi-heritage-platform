package com.chengyi.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class AiReviewResultParser {
    private final ObjectMapper objectMapper;

    public AiReviewResultParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public Optional<ParsedReview> parse(String resultJson) {
        if (resultJson == null || resultJson.isBlank()) {
            return Optional.empty();
        }
        try {
            JsonNode root = objectMapper.readTree(resultJson);
            JsonNode dimensions = root == null ? null : root.get("dimensions");
            if (dimensions == null || !dimensions.isObject()) {
                return Optional.empty();
            }
            int composition = requiredInt(dimensions, "composition", 0, 25);
            int linework = requiredInt(dimensions, "linework", 0, 25);
            int craft = requiredInt(dimensions, "craft", 0, 30);
            int completeness = requiredInt(dimensions, "completeness", 0, 20);
            int totalScore = requiredInt(root, "score", 0, 100);
            return Optional.of(new ParsedReview(composition, linework, craft, completeness, totalScore));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private int requiredInt(JsonNode node, String field, int min, int max) {
        JsonNode value = node.get(field);
        if (value == null || !value.isIntegralNumber() || !value.canConvertToInt()) {
            throw new IllegalArgumentException("invalid score");
        }
        int score = value.intValue();
        if (score < min || score > max) {
            throw new IllegalArgumentException("score out of range");
        }
        return score;
    }

    public record ParsedReview(int composition, int linework, int craft, int completeness, int totalScore) {
    }
}
