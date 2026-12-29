package com.chengyi.ai;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** 通过 ProcessBuilder 参数数组调用 FFmpeg，不经过 shell，输出只进入临时目录。 */
@Component
public class VideoFrameExtractor {

    private static final int FRAME_INTERVAL_SECONDS = 5;
    private static final int MAX_FRAMES = 6;
    private static final int MAX_VIDEO_SECONDS = 60;

    private final AiProperties properties;

    public VideoFrameExtractor(AiProperties properties) {
        this.properties = properties;
    }

    public List<Frame> extract(byte[] videoBytes) {
        Path temp = null;
        try {
            temp = Files.createTempDirectory("chengyi-ai-video-");
            Path video = Files.write(temp.resolve("input.video"), videoBytes);
            Path output = temp.resolve("frame-%02d.jpg");
            List<String> command = List.of(properties.getFfmpegPath(), "-hide_banner", "-loglevel", "error",
                    "-nostdin", "-i", video.toAbsolutePath().normalize().toString(),
                    "-t", String.valueOf(MAX_VIDEO_SECONDS),
                    "-vf", "fps=1/5,scale=768:-2:force_original_aspect_ratio=decrease",
                    "-frames:v", String.valueOf(MAX_FRAMES), "-q:v", "2", output.toString());
            Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            boolean finished = process.waitFor(properties.getReadTimeoutSeconds() + 30L, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new AiException("FFmpeg 抽帧超时，请缩短视频后重试");
            }
            String error = new String(process.getInputStream().readNBytes(2000), StandardCharsets.UTF_8);
            if (process.exitValue() != 0) {
                throw new AiException("FFmpeg 无法解析该视频：" + error.trim());
            }
            List<Path> paths;
            try (var stream = Files.list(temp)) {
                paths = stream.filter(p -> p.getFileName().toString().endsWith(".jpg")).sorted().toList();
            }
            if (paths.isEmpty()) {
                throw new AiException("FFmpeg 未从视频中提取到画面");
            }
            List<Frame> frames = new ArrayList<>();
            for (int i = 0; i < paths.size(); i++) {
                frames.add(new Frame(i + 1, i * FRAME_INTERVAL_SECONDS, Files.readAllBytes(paths.get(i))));
            }
            return frames;
        } catch (AiException ex) {
            throw ex;
        } catch (java.io.IOException ex) {
            throw new AiException("FFmpeg 不可用或视频临时文件创建失败，请安装 FFmpeg 并配置 AI_FFMPEG_PATH", ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiException("FFmpeg 抽帧被中断", ex);
        } finally {
            cleanup(temp);
        }
    }

    private void cleanup(Path temp) {
        if (temp == null) {
            return;
        }
        try (var stream = Files.walk(temp)) {
            stream.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (java.io.IOException ignored) {
                    // 临时文件清理失败不影响真实任务结果。
                }
            });
        } catch (java.io.IOException ignored) {
            // 同上。
        }
    }

    public record Frame(int index, int seconds, byte[] jpeg) {
    }
}
