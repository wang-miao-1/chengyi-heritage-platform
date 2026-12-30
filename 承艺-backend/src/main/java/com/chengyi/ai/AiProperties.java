package com.chengyi.ai;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * AiProperties —— AI 相关配置，对应 application.yml 的 app.ai
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.ai")
public class AiProperties {

    /** zhipu / local / replay */
    private String provider = "zhipu";

    private String baseUrl = "https://open.bigmodel.cn/api/paas/v4";

    private String model = "glm-4.6v-flash";

    /** 智谱免费纯文本模型，用于多图拆招降级汇总等文本推理任务 */
    private String textModel = "glm-4.5-flash";

    /** 为空时点评/识艺/拆招任务会明确失败，提示在 .env 中配置 ZHIPU_API_KEY */
    private String apiKey = "";

    private int connectTimeoutSeconds = 10;

    private int readTimeoutSeconds = 60;

    private int dailyQuota = 50;

    @Value("${AI_IMAGE_BASE_URL:${AI_BASE_URL:https://open.bigmodel.cn/api/paas/v4}}")
    private String imageBaseUrl;

    @Value("${AI_IMAGE_API_KEY:${ZHIPU_API_KEY:}}")
    private String imageApiKey;

    @Value("${AI_IMAGE_MODEL:cogview-3-flash}")
    private String imageModel;

    @Value("${AI_IMAGE_SIZE:1024x1024}")
    private String imageSize;

    @Value("${AI_TTS_BASE_URL:https://api.openai.com/v1}")
    private String ttsBaseUrl;

    @Value("${AI_TTS_API_KEY:}")
    private String ttsApiKey;

    @Value("${AI_TTS_MODEL:gpt-4o-mini-tts}")
    private String ttsModel;

    @Value("${AI_TTS_VOICE:alloy}")
    private String ttsVoice;

    @Value("${AI_FFMPEG_PATH:ffmpeg}")
    private String ffmpegPath;

    @Value("${AI_VIDEO_MAX_BYTES:209715200}")
    private long videoMaxBytes;

    /** 图像生成接口地址：留空时自动复用 AI_BASE_URL（默认智谱开放平台 v4 地址）。 */
    public String resolveImageBaseUrl() {
        if (imageBaseUrl != null && !imageBaseUrl.isBlank()) {
            return imageBaseUrl;
        }
        if (baseUrl != null && !baseUrl.isBlank()) {
            return baseUrl;
        }
        return "https://open.bigmodel.cn/api/paas/v4";
    }

    /** 图像生成优先使用独立配置的 AI_IMAGE_API_KEY，留空时自动复用智谱 ZHIPU_API_KEY。 */
    public String resolveImageApiKey() {
        if (imageApiKey != null && !imageApiKey.isBlank()) {
            return imageApiKey;
        }
        return apiKey;
    }
}
