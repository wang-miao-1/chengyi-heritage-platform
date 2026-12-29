package com.chengyi.dto;

public record AiGenerateResult(Long fileId, String imageUrl, String prompt, String revisedPrompt) {
}
