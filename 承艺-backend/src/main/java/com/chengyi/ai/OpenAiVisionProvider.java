package com.chengyi.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

/**
 * OpenAiVisionProvider —— OpenAI 兼容的视觉模型调用
 * 智谱 GLM-4V 与本地 Ollama 都遵循该协议，切换只需改 app.ai 配置，无需改代码
 */
@Component
public class OpenAiVisionProvider implements AiProvider {

    private final AiProperties props;
    private final ObjectMapper mapper;
    private final PromptBuilder promptBuilder;
    private final ResultValidator validator;
    private final HttpClient httpClient;

    public OpenAiVisionProvider(AiProperties props, ObjectMapper mapper,
                                PromptBuilder promptBuilder, ResultValidator validator) {
        this.props = props;
        this.mapper = mapper;
        this.promptBuilder = promptBuilder;
        this.validator = validator;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(props.getConnectTimeoutSeconds()))
                .build();
    }

    @Override
    public String name() {
        return props.getProvider();
    }

    @Override
    public AiReviewOutput review(AiReviewInput input) {
        String prompt = promptBuilder.build(input);
        String body = buildVisionRequestBody(prompt, input.mime(), input.imageBase64());
        VisionResponse vr = sendVisionRequest(body);
        ReviewResult result = validator.parse(vr.content(), input.craftType());
        return new AiReviewOutput(result, vr.content(), vr.tokens());
    }

    @Override
    public RecognizeOutput recognize(String imageBase64, String mime, String archiveContext) {
        String prompt = buildRecognizePrompt(archiveContext);
        String body = buildVisionRequestBody(prompt, mime, imageBase64);
        VisionResponse vr = sendVisionRequest(body);
        return new RecognizeOutput(vr.content(), vr.tokens());
    }

    @Override
    public RecognizeOutput analyzeImages(String prompt, List<AiImageInput> images) {
        if (images == null || images.isEmpty()) {
            throw new AiException("视觉分析至少需要一张图片");
        }
        String body = buildVisionRequestBody(prompt, images);
        VisionResponse response = sendVisionRequest(body);
        return new RecognizeOutput(response.content(), response.tokens());
    }

    /** 发送通用视觉请求，返回 content + tokens */
    private VisionResponse sendVisionRequest(String body) {
        ensureApiKey();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(props.getBaseUrl() + "/chat/completions"))
                .timeout(Duration.ofSeconds(props.getReadTimeoutSeconds()))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + props.getApiKey())
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiException("模型调用被中断", ex);
        } catch (Exception ex) {
            throw new AiException("模型调用失败：" + ex.getMessage(), ex);
        }

        if (response.statusCode() != 200) {
            String snippet = response.body() == null ? "" : response.body();
            if (snippet.length() > 300) {
                snippet = snippet.substring(0, 300);
            }
            throw new AiException(friendlyError(response.statusCode(), snippet));
        }

        JsonNode root = readTree(response.body());
        String content = extractContent(root);
        Integer tokens = root.path("usage").path("total_tokens").isNumber()
                ? root.path("usage").path("total_tokens").asInt() : null;
        return new VisionResponse(content, tokens);
    }

    private void ensureApiKey() {
        if (props.getApiKey() == null || props.getApiKey().isBlank()) {
            throw new AiException("未配置 ZHIPU_API_KEY，请在环境变量或 application.yml 中填入智谱密钥");
        }
    }

    private String buildRecognizePrompt(String archiveContext) {
        StringBuilder sb = new StringBuilder();
        sb.append("识别图片主体的工艺类别、材质、关键特征。");
        if (archiveContext != null && !archiveContext.isBlank()) {
            sb.append("参考档案：").append(archiveContext).append("。");
        }
        sb.append("严格输出 JSON，不要任何其他文字：{\"craftType\": \"工艺类别\", \"confidence\": 0.0-1.0, \"materials\": [\"材质1\", \"材质2\"], \"brief\": \"一句话描述\"}");
        return sb.toString();
    }

    /** 通用的 chat/completions 请求体构建 */
    private String buildVisionRequestBody(String prompt, String mime, String imageBase64) {
        return buildVisionRequestBody(prompt, List.of(new AiImageInput(imageBase64, mime)));
    }

    private String buildVisionRequestBody(String prompt, List<AiImageInput> images) {
        ObjectNode root = mapper.createObjectNode();
        root.put("model", props.getModel());
        root.put("temperature", 0.2);
        ArrayNode messages = root.putArray("messages");
        ObjectNode user = messages.addObject();
        user.put("role", "user");
        ArrayNode content = user.putArray("content");
        content.addObject().put("type", "text").put("text", prompt);
        for (AiImageInput input : images) {
            ObjectNode image = content.addObject();
            image.put("type", "image_url");
            image.putObject("image_url")
                    .put("url", "data:" + input.mime() + ";base64," + input.base64());
        }
        return root.toString();
    }

    /** sendVisionRequest 的返回值容器 */
    private record VisionResponse(String content, Integer tokens) {
    }

    /**
     * 把智谱的原始错误翻译成可执行的中文提示。
     * 免费模型额度是共享资源包，偶尔会被其他调用占满而返回 1113，这里直接告诉用户怎么办。
     */
    private String friendlyError(int status, String body) {
        if (body.contains("1113") || body.contains("余额不足") || body.contains("资源包")) {
            return "智谱免费额度暂时不可用（错误码 1113：余额不足或无可用资源包）。"
                    + "glm-4v-flash 本身是免费模型，通常是共享免费资源包被占满，"
                    + "请到 open.bigmodel.cn 控制台确认资源包，或稍等几分钟后重试。";
        }
        if (status == 429) {
            return "模型调用触发限流（429），免费模型有并发上限，请稍后重试。";
        }
        if (status == 401 || body.contains("\"code\":\"1001\"") || body.contains("\"code\":\"1002\"")) {
            return "智谱鉴权失败：请检查 ZHIPU_API_KEY 是否正确或已过期。";
        }
        if (body.contains("1211") || body.contains("模型不存在")) {
            return "模型不可用：请确认 app.ai.model 配置的模型已在智谱开放平台开通。";
        }
        return "模型返回状态 " + status + "：" + body;
    }

    private JsonNode readTree(String raw) {
        try {
            return mapper.readTree(raw);
        } catch (Exception ex) {
            throw new AiException("模型响应不是合法 JSON", ex);
        }
    }

    /** 兼容 content 为字符串或分段数组两种返回形态 */
    private String extractContent(JsonNode root) {
        JsonNode content = root.path("choices").path(0).path("message").path("content");
        if (content.isTextual()) {
            return content.asText();
        }
        if (content.isArray()) {
            StringBuilder sb = new StringBuilder();
            for (JsonNode part : content) {
                if (part.hasNonNull("text")) {
                    sb.append(part.get("text").asText());
                }
            }
            if (!sb.isEmpty()) {
                return sb.toString();
            }
        }
        throw new AiException("模型响应中没有可解析的 content");
    }
}
