package com.chengyi.ai;

/**
 * AiProvider —— 模型提供方统一接口
 * 业务只依赖此接口，切换 zhipu / local / replay 不需要改业务代码
 */
import java.util.List;

public interface AiProvider {

    /** 提供方名称，写入 ai_task.provider */
    String name();

    /** 执行一次点评，失败抛 AiException */
    AiReviewOutput review(AiReviewInput input);

    /** 执行一次图像识别（工艺类别/材质等），失败抛 AiException */
    RecognizeOutput recognize(String imageBase64, String mime, String archiveContext);

    /** 多图视觉分析，供视频关键帧拆解使用。 */
    RecognizeOutput analyzeImages(String prompt, List<AiImageInput> images);

    record AiImageInput(String base64, String mime) {
    }

    /** 模型输出：结构化结果 + 原始文本 + token 数 */
    record AiReviewOutput(ReviewResult result, String rawText, Integer tokens) {
    }

    /** 图像识别输出：原始文本 + token 数（结构化解析由上层完成） */
    record RecognizeOutput(String rawText, Integer tokens) {
    }
}
