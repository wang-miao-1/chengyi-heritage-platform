package com.chengyi.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

/** 本地 demo 可选的海外免密钥视觉链路：仅当显式设置 AI_PROVIDER=demo-free 时启用，不劫持智谱配置。 */
@Primary
@Component
@Profile("demo")
@ConditionalOnProperty(prefix = "app.ai", name = "provider", havingValue = "demo-free")
public class DemoFreeVisionProvider implements AiProvider {

    private static final String TEXT_ENDPOINT = "https://text.pollinations.ai/openai";
    private static final String INTERROGATE_ENDPOINT = "https://aihorde.net/api/v2/interrogate";

    private final AiProperties properties;
    private final ObjectMapper mapper;
    private final PromptBuilder promptBuilder;
    private final ResultValidator validator;
    private final HttpClient client;

    public DemoFreeVisionProvider(AiProperties properties, ObjectMapper mapper,
                                  PromptBuilder promptBuilder, ResultValidator validator) {
        this.properties = properties;
        this.mapper = mapper;
        this.promptBuilder = promptBuilder;
        this.validator = validator;
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(properties.getConnectTimeoutSeconds())).build();
    }

    @Override
    public String name() {
        return "demo-free-vision";
    }

    @Override
    public AiReviewOutput review(AiReviewInput input) {
        VisionResponse response = analyzeWithCaptions(promptBuilder.build(input),
                List.of(new AiImageInput(input.imageBase64(), input.mime())));
        ReviewResult result = validator.parse(response.content(), input.craftType());
        return new AiReviewOutput(result, response.content(), response.tokens());
    }

    @Override
    public RecognizeOutput recognize(String imageBase64, String mime, String archiveContext) {
        StringBuilder prompt = new StringBuilder("先识别图片的真实主体，再判断它是否属于非遗工艺作品。");
        if (archiveContext != null && !archiveContext.isBlank()) {
            prompt.append("参考档案：").append(archiveContext).append("。");
        }
        prompt.append("如果主体是苹果、人物、风景等普通物体，craftType 必须直接填写真实主体，")
                .append("不得因为图像有绘画、剪纸或装饰风格就把主体归为绘画、剪纸、刺绣等工艺类别。")
                .append("例如苹果图片的 craftType 就是“苹果”，materials 可填可见材质，无法确定时返回空数组。")
                .append("只有画面主体本身就是可辨识的工艺制品时，才填写对应工艺类别。")
                .append("严格输出 JSON，不要任何其他文字：{\"craftType\":\"工艺类别或真实主体\",")
                .append("\"confidence\":0.0-1.0,\"materials\":[\"材质1\",\"材质2\"],")
                .append("\"brief\":\"一句话准确描述真实主体及可见特征，不得编造\"}");
        VisionResponse response = analyzeWithCaptions(prompt.toString(),
                List.of(new AiImageInput(imageBase64, mime)));
        return new RecognizeOutput(response.content(), response.tokens());
    }

    @Override
    public RecognizeOutput analyzeImages(String prompt, List<AiImageInput> images) {
        if (images == null || images.isEmpty()) {
            throw new AiException("视觉分析至少需要一张图片");
        }
        VisionResponse response = analyzeWithCaptions(prompt, images);
        return new RecognizeOutput(response.content(), response.tokens());
    }

    private VisionResponse analyzeWithCaptions(String prompt, List<AiImageInput> images) {
        StringBuilder visualContext = new StringBuilder();
        for (int i = 0; i < images.size(); i++) {
            String caption = caption(images.get(i).base64());
            visualContext.append("图片 ").append(i + 1).append("：").append(caption).append('\n');
        }
        String combinedPrompt = prompt + "\n\n以下是视觉模型对真实输入图片逐张生成的描述。"
                + "只能依据这些可见信息分析，不得编造描述中不存在的细节：\n" + visualContext;
        return complete(combinedPrompt);
    }

    private String caption(String imageBase64) {
        ObjectNode body = mapper.createObjectNode();
        body.put("source_image", imageBase64);
        ArrayNode forms = body.putArray("forms");
        forms.addObject().put("name", "caption");
        HttpRequest submit = hordeRequest(INTERROGATE_ENDPOINT + "/async")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8)).build();
        String id = readTree(send(submit, "提交免费视觉分析")).path("id").asText("");
        if (id.isBlank()) {
            throw new AiException("免费视觉分析未返回任务 ID");
        }

        long deadline = System.nanoTime() + Duration.ofSeconds(properties.getReadTimeoutSeconds() * 4L).toNanos();
        String lastPollingError = null;
        try {
            while (System.nanoTime() < deadline) {
                HttpRequest statusRequest = hordeRequest(INTERROGATE_ENDPOINT + "/status/" + id).GET().build();
                JsonNode status;
                try {
                    status = readTree(send(statusRequest, "查询免费视觉分析"));
                } catch (AiException ex) {
                    // 匿名 worker 排队期间可能出现临时网络错误，保留任务并继续轮询。
                    lastPollingError = ex.getMessage();
                    Thread.sleep(2000);
                    continue;
                }
                String state = status.path("state").asText("");
                if ("done".equals(state)) {
                    JsonNode result = status.path("forms").path(0).path("result");
                    String caption = result.isTextual() ? result.asText() : result.path("caption").asText("");
                    if (caption.isBlank()) {
                        throw new AiException("免费视觉分析返回空描述");
                    }
                    return caption;
                }
                if ("faulted".equals(state) || "cancelled".equals(state)) {
                    throw new AiException("免费视觉分析 worker 执行失败");
                }
                Thread.sleep(2000);
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiException("免费视觉分析被中断", ex);
        }
        throw new AiException("免费视觉分析排队超时，请稍后重试"
                + (lastPollingError == null ? "" : "；最后查询错误：" + lastPollingError));
    }

    private VisionResponse complete(String prompt) {
        ObjectNode body = mapper.createObjectNode();
        body.put("model", "openai");
        body.put("temperature", 0.2);
        body.put("max_tokens", 3000);
        ArrayNode messages = body.putArray("messages");
        messages.addObject().put("role", "user").put("content", prompt);
        HttpRequest request = HttpRequest.newBuilder(URI.create(TEXT_ENDPOINT))
                .timeout(Duration.ofSeconds(properties.getReadTimeoutSeconds()))
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8)).build();
        DemoFreeRateLimiter.awaitTextSlot();
        JsonNode root = readTree(send(request, "免费文本分析"));
        JsonNode content = root.path("choices").path(0).path("message").path("content");
        String text;
        if (content.isTextual()) {
            text = content.asText();
        } else {
            StringBuilder joined = new StringBuilder();
            for (JsonNode part : content) {
                if (part.hasNonNull("text")) {
                    joined.append(part.path("text").asText());
                }
            }
            text = joined.toString();
        }
        if (text == null || text.isBlank()) {
            throw new AiException("免费文本分析返回空内容");
        }
        Integer tokens = root.path("usage").path("total_tokens").isNumber()
                ? root.path("usage").path("total_tokens").asInt() : null;
        return new VisionResponse(text, tokens);
    }

    private HttpRequest.Builder hordeRequest(String uri) {
        return HttpRequest.newBuilder(URI.create(uri))
                .timeout(Duration.ofSeconds(properties.getReadTimeoutSeconds()))
                .header("Content-Type", "application/json")
                .header("apikey", "0000000000")
                .header("Client-Agent", "chengyi-local:1.0:local-demo");
    }

    private String send(HttpRequest request, String operation) {
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                String body = response.body() == null ? "" : response.body();
                throw new AiException(operation + "返回 HTTP " + response.statusCode() + "："
                        + body.substring(0, Math.min(body.length(), 400)));
            }
            return response.body();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiException(operation + "被中断", ex);
        } catch (AiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiException(operation + "失败：" + ex.getMessage(), ex);
        }
    }

    private JsonNode readTree(String raw) {
        try {
            return mapper.readTree(raw);
        } catch (Exception ex) {
            throw new AiException("免费 AI 响应不是合法 JSON", ex);
        }
    }

    private record VisionResponse(String content, Integer tokens) {
    }
}
