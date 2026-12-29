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

    private String model = "glm-4v-flash";

    /** 为空时点评任务会明确失败，提示配置 ZHIPU_API_KEY */
    private String apiKey = "";

    private int connectTimeoutSeconds = 10;

    private int readTimeoutSeconds = 60;

    private int dailyQuota = 50;

    @Value("${AI_IMAGE_BASE_URL:https://api.openai.com/v1}")
    private String imageBaseUrl;

    @Value("${AI_IMAGE_API_KEY:}")
    private String imageApiKey;

    @Value("${AI_IMAGE_MODEL:gpt-image-1}")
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
}
