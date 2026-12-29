package com.chengyi.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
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

/** 使用 JDK HttpClient 对接 OpenAI 兼容 images/generations、images/edits 与 audio/speech。 */
@Component
public class OpenAiMediaProvider implements AiMediaProvider {

    private static final int MAX_ARTIFACT_BYTES = 25 * 1024 * 1024;

    private final AiProperties props;
    private final ObjectMapper mapper;
    private final HttpClient client;

    public OpenAiMediaProvider(AiProperties props, ObjectMapper mapper) {
        this.props = props;
        this.mapper = mapper;
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(props.getConnectTimeoutSeconds())).build();
    }

    @Override
    public GeneratedImage generateImage(String prompt, byte[] referenceBytes, String referenceMime) {
        requireKey(props.getImageApiKey(), "AI_IMAGE_API_KEY", "AI 生纹");
        try {
            boolean edit = referenceBytes != null && referenceBytes.length > 0;
            String endpoint = stripSlash(props.getImageBaseUrl()) + (edit ? "/images/edits" : "/images/generations");
            HttpRequest request;
            if (edit) {
                request = multipartImageRequest(endpoint, prompt, referenceBytes, referenceMime);
            } else {
                ObjectNode body = mapper.createObjectNode();
                body.put("model", props.getImageModel());
                body.put("prompt", prompt);
                body.put("size", props.getImageSize());
                request = jsonRequest(endpoint, props.getImageApiKey(), body.toString());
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
            Integer tokens = root.path("usage").path("total_tokens").isNumber()
                    ? root.path("usage").path("total_tokens").asInt() : null;
            return new GeneratedImage(bytes, mime, revised, tokens);
        } catch (AiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiException("图像 Provider 响应解析失败：" + safeMessage(ex), ex);
        }
    }

    @Override
    public GeneratedAudio synthesize(String text, String voice) {
        requireKey(props.getTtsApiKey(), "AI_TTS_API_KEY", "TTS 讲解");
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

    private HttpRequest multipartImageRequest(String endpoint, String prompt, byte[] image, String mime) {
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
                .header("Authorization", "Bearer " + props.getImageApiKey())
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
        if (!"https".equalsIgnoreCase(uri.getScheme()) && !"http".equalsIgnoreCase(uri.getScheme())) {
            throw new AiException("图像 Provider 返回了不支持的下载协议");
        }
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
            throw new AiException(capability + "未配置 " + variable + "，密钥只应在服务端环境变量中设置");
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
