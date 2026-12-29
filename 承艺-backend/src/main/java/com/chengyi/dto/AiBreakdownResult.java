package com.chengyi.dto;

import java.util.List;

public record AiBreakdownResult(List<Frame> frames, List<Step> steps, String narrationText) {
    public record Frame(int index, int seconds, String time, String imageUrl, String description) {
    }

    public record Step(int seq, String title, String content) {
    }
}
