package com.chengyi.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;

/** 对接智谱免费 CogView-3-Flash 及 OpenAI 兼容图像/语音接口，默认复用 ZHIPU_API_KEY。 */
@Component
public class OpenAiMediaProvider implements AiMediaProvider {

    private static final int MAX_ARTIFACT_BYTES = 25 * 1024 * 1024;

    private final AiProperties props;
    private final ObjectMapper mapper;
    private final HttpClient client;
    private final ObjectProvider<OpenAiVisionProvider> visionProvider;

    public OpenAiMediaProvider(AiProperties props, ObjectMapper mapper,
                               ObjectProvider<OpenAiVisionProvider> visionProvider) {
        this.props = props;
        this.mapper = mapper;
        this.visionProvider = visionProvider;
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(props.getConnectTimeoutSeconds())).build();
    }

    @Override
    public String name() {
        return isZhipuImageEndpoint() ? "zhipu" : "openai";
    }

    @Override
    public GeneratedImage generateImage(String prompt, byte[] referenceBytes, String referenceMime) {
        String apiKey = props.resolveImageApiKey();
        requireKey(apiKey, "ZHIPU_API_KEY", "AI 生纹");
        try {
            boolean hasReference = referenceBytes != null && referenceBytes.length > 0;
            boolean zhipuMode = isZhipuImageEndpoint();
            String finalPrompt = prompt;
            String refSummary = null;
            HttpRequest request;
            if (hasReference && zhipuMode) {
                // 智谱免费 CogView-3-Flash 仅开放文生图接口，先用免费视觉模型提取参考图特征再融合生成。
                OpenAiVisionProvider vision = visionProvider.getIfAvailable();
                if (vision != null) {
                    refSummary = vision.describeReferenceImage(referenceBytes, referenceMime);
                    finalPrompt = "参考图视觉特征：" + refSummary
                            + "。请保留上述构图与纹样特征并结合以下需求创作：" + prompt;
                }
                ObjectNode body = mapper.createObjectNode();
                body.put("model", props.getImageModel());
                body.put("prompt", finalPrompt);
                body.put("size", props.getImageSize());
                request = jsonRequest(stripSlash(props.resolveImageBaseUrl()) + "/images/generations",
                        apiKey, body.toString());
            } else if (hasReference) {
                String endpoint = stripSlash(props.resolveImageBaseUrl()) + "/images/edits";
                request = multipartImageRequest(endpoint, apiKey, prompt, referenceBytes, referenceMime);
            } else {
                ObjectNode body = mapper.createObjectNode();
                body.put("model", props.getImageModel());
                body.put("prompt", finalPrompt);
                body.put("size", props.getImageSize());
                request = jsonRequest(stripSlash(props.resolveImageBaseUrl()) + "/images/generations",
                        apiKey, body.toString());
            }
            JsonNode root = mapper.readTree(send(request, "图像生成"));
            JsonNode data = root.path("data").path(0);
            byte[] bytes;
            String mime = "image/png";
            if (data.hasNonNull("b64_json")) {
                bytes = Base64.getDecoder().decode(data.get("b64_json").asText());
            } else if (data.hasNonNull("url")) {
                bytes = download(URI.create(data.get("url").asText()));
            } else {
                throw new AiException("图像 Provider 响应缺少 data[0].url 或 b64_json");
            }
            if (bytes.length == 0 || bytes.length > MAX_ARTIFACT_BYTES) {
                throw new AiException("生成图片为空或超过 25MB");
            }
            String revised = data.path("revised_prompt").asText(null);
            if ((revised == null || revised.isBlank()) && refSummary != null) {
                revised = "参考图特征：" + refSummary;
            }
            Integer tokens = root.path("usage").path("total_tokens").isNumber()
                    ? root.path("usage").path("total_tokens").asInt() : null;
            return new GeneratedImage(bytes, mime, revised, tokens);
        } catch (AiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiException("图像 Provider 响应解析失败：" + safeMessage(ex), ex);
        }
    }

    private boolean isZhipuImageEndpoint() {
        String baseUrl = props.resolveImageBaseUrl().toLowerCase();
        String model = props.getImageModel() == null ? "" : props.getImageModel().toLowerCase();
        return baseUrl.contains("bigmodel.cn") || model.startsWith("cogview");
    }

    @Override
    public GeneratedAudio synthesize(String text, String voice) {
        if (props.getTtsApiKey() == null || props.getTtsApiKey().isBlank()) {
            throw new AiException("智谱暂无永久免费云端 TTS API，请直接使用页面的「浏览器免费朗读」功能；如需生成 MP3 请在 .env 中配置 AI_TTS_API_KEY。");
        }
        ObjectNode body = mapper.createObjectNode();
        body.put("model", props.getTtsModel());
        body.put("input", text);
        body.put("voice", voice == null || voice.isBlank() ? props.getTtsVoice() : voice);
        body.put("response_format", "mp3");
        HttpRequest request = jsonRequest(stripSlash(props.getTtsBaseUrl()) + "/audio/speech",
                props.getTtsApiKey(), body.toString());
        try {
            HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new AiException(providerError("TTS", response.statusCode(),
                        new String(response.body(), StandardCharsets.UTF_8)));
            }
            byte[] bytes = response.body();
            if (bytes == null || bytes.length == 0 || bytes.length > MAX_ARTIFACT_BYTES) {
                throw new AiException("TTS Provider 返回空音频或音频超过 25MB");
            }
            String mime = response.headers().firstValue("Content-Type").orElse("audio/mpeg");
            return new GeneratedAudio(bytes, mime);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiException("TTS 调用被中断", ex);
        } catch (AiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiException("TTS 调用失败：" + safeMessage(ex), ex);
        }
    }

    private HttpRequest multipartImageRequest(String endpoint, String apiKey, String prompt, byte[] image, String mime) {
        String boundary = "chengyi-" + UUID.randomUUID();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        try {
            writeField(body, boundary, "model", props.getImageModel());
            writeField(body, boundary, "prompt", prompt);
            writeField(body, boundary, "size", props.getImageSize());
            write(body, "--" + boundary + "\r\n");
            String ext = "image/png".equals(mime) ? "png" : "image/webp".equals(mime) ? "webp" : "jpg";
            write(body, "Content-Disposition: form-data; name=\"image\"; filename=\"reference." + ext + "\"\r\n");
            write(body, "Content-Type: " + mime + "\r\n\r\n");
            body.write(image);
            write(body, "\r\n--" + boundary + "--\r\n");
        } catch (Exception ex) {
            throw new AiException("构造参考图请求失败", ex);
        }
        return HttpRequest.newBuilder().uri(URI.create(endpoint))
                .timeout(Duration.ofSeconds(props.getReadTimeoutSeconds()))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build();
    }

    private void writeField(ByteArrayOutputStream body, String boundary, String name, String value) throws Exception {
        write(body, "--" + boundary + "\r\n");
        write(body, "Content-Disposition: form-data; name=\"" + name + "\"\r\n\r\n");
        write(body, value + "\r\n");
    }

    private void write(ByteArrayOutputStream body, String value) throws Exception {
        body.write(value.getBytes(StandardCharsets.UTF_8));
    }

    private HttpRequest jsonRequest(String endpoint, String key, String body) {
        return HttpRequest.newBuilder().uri(URI.create(endpoint))
                .timeout(Duration.ofSeconds(props.getReadTimeoutSeconds()))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + key)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build();
    }

    private String send(HttpRequest request, String operation) {
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new AiException(providerError(operation, response.statusCode(), response.body()));
            }
            return response.body();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiException(operation + "调用被中断", ex);
        } catch (AiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiException(operation + "调用失败：" + safeMessage(ex), ex);
        }
    }

    private byte[] download(URI uri) {
        ExternalUrlGuard.validate(uri);
        HttpRequest request = HttpRequest.newBuilder().uri(uri)
                .timeout(Duration.ofSeconds(props.getReadTimeoutSeconds())).GET().build();
        try {
            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new AiException("下载生成图片失败，HTTP " + response.statusCode());
            }
            try (InputStream input = response.body()) {
                byte[] bytes = input.readNBytes(MAX_ARTIFACT_BYTES + 1);
                if (bytes.length > MAX_ARTIFACT_BYTES) {
                    throw new AiException("生成图片超过 25MB");
                }
                return bytes;
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiException("下载生成图片被中断", ex);
        } catch (AiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiException("下载生成图片失败：" + safeMessage(ex), ex);
        }
    }

    private void requireKey(String key, String variable, String capability) {
        if (key == null || key.isBlank()) {
            throw new AiException(capability + "未配置 " + variable + "，请在项目根目录 .env 文件中填入智谱 API Key 后重启后端");
        }
    }

    private String providerError(String operation, int status, String body) {
        String snippet = body == null ? "" : body;
        if (snippet.length() > 400) {
            snippet = snippet.substring(0, 400);
        }
        return operation + " Provider 返回 HTTP " + status + "：" + snippet;
    }

    private String stripSlash(String value) {
        if (value == null || value.isBlank()) {
            throw new AiException("AI Provider base URL 未配置");
        }
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    private String safeMessage(Exception ex) {
        return ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
    }
}
