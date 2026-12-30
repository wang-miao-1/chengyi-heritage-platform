package com.chengyi.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

/** 本地 demo 可选的海外免密钥媒体服务：仅当显式设置 AI_PROVIDER=demo-free 时启用，不劫持智谱配置。 */
@Primary
@Component
@Profile("demo")
@ConditionalOnProperty(prefix = "app.ai", name = "provider", havingValue = "demo-free")
public class DemoFreeMediaProvider implements AiMediaProvider {

    private static final int MAX_ARTIFACT_BYTES = 25 * 1024 * 1024;
    private static final int IMAGE_ATTEMPTS = 3;
    private static final long IMAGE_RETRY_DELAY_MILLIS = 8000L;
    private static final String IMAGE_ENDPOINT = "https://image.pollinations.ai/prompt/";
    private static final String TEXT_ENDPOINT = "https://text.pollinations.ai/";
    private static final String HORDE_ENDPOINT = "https://aihorde.net/api/v2/generate";

    private final AiProperties properties;
    private final ObjectMapper mapper;
    private final HttpClient client;

    public DemoFreeMediaProvider(AiProperties properties, ObjectMapper mapper) {
        this.properties = properties;
        this.mapper = mapper;
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(properties.getConnectTimeoutSeconds())).build();
    }

    @Override
    public String name() {
        return "demo-free-media";
    }

    @Override
    public GeneratedImage generateImage(String prompt, byte[] referenceBytes, String referenceMime) {
        CraftStyleGuide.Style style = CraftStyleGuide.detect(prompt);
        String subject = translateImageRequest(prompt);
        String styledPrompt = CraftStyleGuide.buildPrompt(style, subject);
        if (referenceBytes != null && referenceBytes.length > 0) {
            return generateFromReference(styledPrompt, style, referenceBytes);
        }
        // 优先走 Pollinations flux：构图还原更稳定，失败再退回 AI Horde（带负向词控制画风）。
        try {
            Artifact image = generateByPollinations(styledPrompt);
            return finalize(image, style, "Pollinations flux（匿名免费）");
        } catch (Exception ignored) {
            // Pollinations 高峰期会限流，继续走 Horde，保证任务能出图。
        }
        Artifact image = generateTextImageByHorde(styledPrompt, style);
        return finalize(image, style, "AI Horde（匿名免费）");
    }

    /** 根据门类决定是否做剪纸二值化后处理，并生成带门类标注的产物信息。 */
    private GeneratedImage finalize(Artifact image, CraftStyleGuide.Style style, String baseProvider) {
        if (style.flatten) {
            byte[] flattened = PaperCutRenderer.flatten(image.bytes());
            return new GeneratedImage(flattened, "image/png", baseProvider + "·" + style.type.label(), null);
        }
        return new GeneratedImage(image.bytes(), image.mime(), baseProvider + "·" + style.type.label(), null);
    }

    private Artifact generateByPollinations(String prompt) {
        String encodedPrompt = URLEncoder.encode(prompt, StandardCharsets.UTF_8).replace("+", "%20");
        DemoFreeRateLimiter.awaitImageSlot();
        AiException last = null;
        for (String model : new String[]{"flux", "sana"}) {
            String uri = IMAGE_ENDPOINT + encodedPrompt + "?width=1024&height=1024&model=" + model + "&nologo=true";
            for (int attempt = 1; attempt <= 4; attempt++) {
                try {
                    return downloadWithRetry(URI.create(uri), "免费生纹");
                } catch (AiException ex) {
                    last = ex;
                    if (!isCapacityError(ex.getMessage()) || attempt == 4) {
                        break;
                    }
                    sleepQuietly(IMAGE_RETRY_DELAY_MILLIS);
                }
            }
        }
        throw last == null ? new AiException("免费生纹失败") : last;
    }

    /** AI Horde 匿名文生图：512x512、12 步，控制在免费额度内，负向词按门类控制画风。 */
    private Artifact generateTextImageByHorde(String prompt, CraftStyleGuide.Style style) {
        try {
            ObjectNode body = mapper.createObjectNode();
            body.put("prompt", prompt);
            body.put("nsfw", false);
            body.put("censor_nsfw", true);
            body.putArray("models").add("Deliberate").add("Dreamshaper");
            ObjectNode params = body.putObject("params");
            params.put("n", 1);
            params.put("width", 512);
            params.put("height", 512);
            params.put("steps", 12);
            params.put("cfg_scale", 7);
            params.put("sampler_name", "k_euler_a");
            params.put("negative_prompt", style.negative);

            HttpRequest request = hordeRequest(HORDE_ENDPOINT + "/async")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8)).build();
            JsonNode submitted = mapper.readTree(sendText(request, "免费生纹"));
            String id = submitted.path("id").asText("");
            if (id.isBlank()) {
                throw new AiException("免费生纹未返回任务 ID");
            }

            long deadline = System.nanoTime() + Duration.ofSeconds(90).toNanos();
            while (System.nanoTime() < deadline) {
                HttpRequest checkRequest = hordeRequest(HORDE_ENDPOINT + "/check/" + id).GET().build();
                JsonNode check = mapper.readTree(sendText(checkRequest, "查询生纹进度"));
                if (check.path("faulted").asBoolean()) {
                    throw new AiException("免费生纹 worker 执行失败");
                }
                if (check.path("done").asBoolean()) {
                    HttpRequest statusRequest = hordeRequest(HORDE_ENDPOINT + "/status/" + id).GET().build();
                    JsonNode status = mapper.readTree(sendText(statusRequest, "读取生纹结果"));
                    String imageUrl = status.path("generations").path(0).path("img").asText("");
                    if (imageUrl.isBlank()) {
                        throw new AiException("免费生纹返回空图片");
                    }
                    return imageUrl.startsWith("http")
                            ? downloadWithRetry(URI.create(imageUrl), "下载生纹结果")
                            : new Artifact(Base64.getDecoder().decode(imageUrl), "image/png");
                }
                Thread.sleep(2500);
            }
            throw new AiException("免费生纹排队超时");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiException("免费生纹被中断", ex);
        } catch (AiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiException("免费生纹失败：" + ex.getMessage(), ex);
        }
    }

    private Artifact downloadWithRetry(URI uri, String operation) {
        AiException last = null;
        for (int attempt = 1; attempt <= IMAGE_ATTEMPTS; attempt++) {
            try {
                return download(uri, operation);
            } catch (AiException ex) {
                last = ex;
                if (!isCapacityError(ex.getMessage()) || attempt == IMAGE_ATTEMPTS) {
                    throw ex;
                }
                sleepQuietly(IMAGE_RETRY_DELAY_MILLIS);
            }
        }
        throw last == null ? new AiException(operation + "失败") : last;
    }

    /** 免费接口在高峰期会返回 402/429/5xx，这类错误可以重试。 */
    private boolean isCapacityError(String message) {
        if (message == null) {
            return false;
        }
        return message.contains("HTTP 402") || message.contains("HTTP 429")
                || message.contains("HTTP 5") || message.contains("超时");
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private String translateImageRequest(String prompt) {
        String instruction = "Rewrite the user's request as a short English phrase describing ONLY the main physical object, "
                + "for example 'a red apple fruit' or 'a crane bird'. Keep the object and requested colors. "
                + "Never output brand names, logos, symbols, paper-cut, illustration or photo. "
                + "Return only the phrase, without explanation. User request: " + prompt;
        String encodedInstruction = URLEncoder.encode(instruction, StandardCharsets.UTF_8).replace("+", "%20");
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(TEXT_ENDPOINT + encodedInstruction))
                    .timeout(Duration.ofSeconds(properties.getReadTimeoutSeconds())).GET().build();
            DemoFreeRateLimiter.awaitTextSlot();
            String translated = sendText(request, "转换生纹需求").trim();
            if (translated.isBlank() || translated.length() > 4000) {
                throw new AiException("转换生纹需求返回内容为空或过长");
            }
            String lowered = translated.toLowerCase();
            if (lowered.contains("logo") || lowered.contains("brand") || lowered.contains("trademark")) {
                // 模型容易把“苹果”画成品牌 Logo，命中后回退为用户原描述。
                return prompt;
            }
            return translated;
        } catch (Exception ex) {
            // 翻译只是锦上添花，失败时直接使用用户原描述，避免任务整体失败。
            return prompt;
        }
    }

    @Override
    public GeneratedAudio synthesize(String text, String voice) {
        Path output = null;
        try {
            output = Files.createTempFile("chengyi-tts-", ".mp3");
            String selectedVoice = voice != null && voice.matches("^zh-CN-[A-Za-z0-9-]+$")
                    ? voice : "zh-CN-XiaoxiaoNeural";
            String python = System.getProperty("AI_DEMO_PYTHON");
            if (python == null || python.isBlank()) {
                python = System.getenv().getOrDefault("AI_DEMO_PYTHON", "python");
            }
            Process process = new ProcessBuilder(python, "-m", "edge_tts", "--voice", selectedVoice,
                    "--text=" + text, "--write-media", output.toString())
                    .redirectErrorStream(true).start();
            boolean finished = process.waitFor(properties.getReadTimeoutSeconds(), TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new AiException("免费 TTS 调用超时");
            }
            String details = new String(process.getInputStream().readNBytes(4096), StandardCharsets.UTF_8);
            if (process.exitValue() != 0) {
                throw new AiException("免费 TTS 调用失败：" + details.trim());
            }
            if (Files.size(output) == 0 || Files.size(output) > MAX_ARTIFACT_BYTES) {
                throw new AiException("免费 TTS 返回空音频或音频超过 25MB");
            }
            return new GeneratedAudio(Files.readAllBytes(output), "audio/mpeg");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiException("免费 TTS 调用被中断", ex);
        } catch (AiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiException("免费 TTS 调用失败：" + ex.getMessage(), ex);
        } finally {
            if (output != null) {
                try {
                    Files.deleteIfExists(output);
                } catch (Exception ignored) {
                    // 临时文件清理失败不影响已生成的音频结果。
                }
            }
        }
    }

    private GeneratedImage generateFromReference(String prompt, CraftStyleGuide.Style style, byte[] referenceBytes) {
        try {
            ObjectNode body = mapper.createObjectNode();
            // 参考图按识别到的门类重绘，避免直接输出原图照片质感。
            body.put("prompt", prompt);
            body.put("nsfw", false);
            body.put("censor_nsfw", true);
            body.put("source_image", Base64.getEncoder().encodeToString(referenceBytes));
            body.put("source_processing", "img2img");
            ObjectNode params = body.putObject("params");
            params.put("n", 1);
            params.put("width", 512);
            params.put("height", 512);
            params.put("steps", 12);
            params.put("cfg_scale", 7);
            params.put("sampler_name", "k_euler_a");
            params.put("denoising_strength", 0.65);
            params.put("negative_prompt", style.negative);

            HttpRequest request = hordeRequest(HORDE_ENDPOINT + "/async")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8)).build();
            JsonNode submitted = mapper.readTree(sendText(request, "免费参考图生纹"));
            String id = submitted.path("id").asText("");
            if (id.isBlank()) throw new AiException("免费参考图生纹未返回任务 ID");

            long deadline = System.nanoTime() + Duration.ofSeconds(properties.getReadTimeoutSeconds() * 2L).toNanos();
            while (System.nanoTime() < deadline) {
                HttpRequest checkRequest = hordeRequest(HORDE_ENDPOINT + "/check/" + id).GET().build();
                JsonNode check = mapper.readTree(sendText(checkRequest, "查询参考图生纹"));
                if (check.path("faulted").asBoolean()) throw new AiException("免费参考图生纹 worker 执行失败");
                if (check.path("done").asBoolean()) {
                    HttpRequest statusRequest = hordeRequest(HORDE_ENDPOINT + "/status/" + id).GET().build();
                    JsonNode status = mapper.readTree(sendText(statusRequest, "读取参考图生纹"));
                    String image = status.path("generations").path(0).path("img").asText("");
                    if (image.isBlank()) throw new AiException("免费参考图生纹返回空图片");
                    Artifact artifact = image.startsWith("https://") || image.startsWith("http://")
                            ? download(URI.create(image), "下载参考图生纹")
                            : new Artifact(Base64.getDecoder().decode(image), "image/png");
                    return finalize(artifact, style, "AI Horde（匿名免费·参考图）");
                }
                Thread.sleep(2000);
            }
            throw new AiException("免费参考图生纹排队超时，请稍后重试");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiException("免费参考图生纹被中断", ex);
        } catch (AiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiException("免费参考图生纹失败：" + ex.getMessage(), ex);
        }
    }

    private HttpRequest.Builder hordeRequest(String uri) {
        return HttpRequest.newBuilder(URI.create(uri))
                .timeout(Duration.ofSeconds(properties.getReadTimeoutSeconds()))
                .header("Content-Type", "application/json")
                .header("apikey", "0000000000")
                .header("Client-Agent", "chengyi-local:1.0:local-demo");
    }

    private String sendText(HttpRequest request, String operation) throws Exception {
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            String body = response.body() == null ? "" : response.body();
            throw new AiException(operation + "返回 HTTP " + response.statusCode() + "："
                    + body.substring(0, Math.min(body.length(), 400)));
        }
        return response.body();
    }

    private Artifact download(URI uri, String operation) {
        try {
            ExternalUrlGuard.validate(uri);
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(properties.getReadTimeoutSeconds())).GET().build();
            HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new AiException(operation + "返回 HTTP " + response.statusCode());
            }
            byte[] bytes = response.body();
            if (bytes == null || bytes.length == 0 || bytes.length > MAX_ARTIFACT_BYTES) {
                throw new AiException(operation + "返回空图片或图片超过 25MB");
            }
            String mime = response.headers().firstValue("Content-Type").orElse("image/jpeg").split(";")[0];
            if (!mime.startsWith("image/")) throw new AiException(operation + "未返回图片内容");
            return new Artifact(bytes, mime);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiException(operation + "被中断", ex);
        } catch (AiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiException(operation + "失败：" + ex.getMessage(), ex);
        }
    }

    private record Artifact(byte[] bytes, String mime) {
    }
}
