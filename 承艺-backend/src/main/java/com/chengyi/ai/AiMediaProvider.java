package com.chengyi.ai;

/** 图像/音频 Provider。 */
public interface AiMediaProvider {

    default String name() {
        return "openai-compatible-media";
    }

    GeneratedImage generateImage(String prompt, byte[] referenceBytes, String referenceMime);

    GeneratedAudio synthesize(String text, String voice);

    record GeneratedImage(byte[] bytes, String mime, String revisedPrompt, Integer tokens) {
    }

    record GeneratedAudio(byte[] bytes, String mime) {
    }
}
