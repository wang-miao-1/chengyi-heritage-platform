package com.chengyi.ai;

/**
 * AiReviewInput —— 交给模型的一次点评输入
 * 图片以 base64 传递，避免模型侧无法访问内网地址
 */
public record AiReviewInput(
        String archiveName,
        String craftType,
        String stepTitles,
        String imageBase64,
        String mime
) {
}
