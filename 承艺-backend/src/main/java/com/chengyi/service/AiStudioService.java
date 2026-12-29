package com.chengyi.service;

import com.chengyi.ai.AiException;
import com.chengyi.ai.AiMediaProvider;
import com.chengyi.ai.AiProperties;
import com.chengyi.ai.AiProvider;
import com.chengyi.ai.CraftStyleGuide;
import com.chengyi.ai.VideoFrameExtractor;
import com.chengyi.common.BizException;
import com.chengyi.dto.AiBreakdownResult;
import com.chengyi.dto.AiGenerateRequest;
import com.chengyi.dto.AiGenerateResult;
import com.chengyi.dto.AiTtsRequest;
import com.chengyi.dto.AiTtsResult;
import com.chengyi.entity.AiTask;
import com.chengyi.entity.Archive;
import com.chengyi.entity.FileAsset;
import com.chengyi.mapper.ArchiveMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/** AI 拆招、生纹与 TTS 的异步任务编排。 */
@Slf4j
@Service
public class AiStudioService {

    private final AiTaskManager taskManager;
    private final AiReviewService reviewService;
    private final AiRecognizeService recognizeService;
    private final StorageService storageService;
    private final ArchiveMapper archiveMapper;
    private final AiProvider visionProvider;
    private final AiMediaProvider mediaProvider;
    private final VideoFrameExtractor frameExtractor;
    private final AiProperties properties;
    private final ObjectMapper objectMapper;

    public AiStudioService(AiTaskManager taskManager, AiReviewService reviewService,
                           AiRecognizeService recognizeService, StorageService storageService,
                           ArchiveMapper archiveMapper, AiProvider visionProvider, AiMediaProvider mediaProvider,
                           VideoFrameExtractor frameExtractor, AiProperties properties, ObjectMapper objectMapper) {
        this.taskManager = taskManager;
        this.reviewService = reviewService;
        this.recognizeService = recognizeService;
        this.storageService = storageService;
        this.archiveMapper = archiveMapper;
        this.visionProvider = visionProvider;
        this.mediaProvider = mediaProvider;
        this.frameExtractor = frameExtractor;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public Long startBreakdown(Long userId, FileAsset video, Long archiveId) {
        storageService.requireOwned(video.getId(), userId);
        Archive archive = requireArchive(archiveId);
        AiTask task = visionTask(userId, "BREAKDOWN");
        task.setArchiveId(archiveId);
        task.setCraftType(archive == null ? null : archive.getCraftType());
        task.setInputUrl(video.getUrl());
        task.setInputSha256(video.getSha256());
        task.setRequestJson(taskManager.json(new BreakdownRequest(video.getId(), archiveId)));
        return taskManager.submit(task, null, this::runBreakdown);
    }

    public Long startGenerate(Long userId, AiGenerateRequest input) {
        Archive archive = requireArchive(input.archiveId());
        FileAsset reference = input.referenceFileId() == null ? null
                : storageService.requireOwned(input.referenceFileId(), userId);
        if (reference != null && reference.getMime() != null && !reference.getMime().startsWith("image/")) {
            throw new BizException("参考文件必须是图片");
        }
        // 生纹仅服务非遗门类：选择了非遗档案即按档案门类放行；未选档案时需在描述中命中已知门类，
        // 否则直接给出引导说明，避免生成与非遗无关的内容、也避免错误套用某一门类风格。
        if (archive == null) {
            CraftStyleGuide.Style style = CraftStyleGuide.detect(input.prompt());
            if (style.type == CraftStyleGuide.CraftType.GENERAL) {
                throw new BizException("AI 生纹仅支持非遗工艺门类，请在描述中包含具体门类，例如："
                        + CraftStyleGuide.supportedCraftsText()
                        + "；或在上方选择一个非遗档案后再生成。");
            }
        }
        AiTask task = new AiTask();
        task.setUserId(userId);
        task.setTaskType("GENERATE");
        task.setProvider(mediaProvider.name());
        task.setModel(properties.getImageModel());
        task.setPromptVersion(1);
        task.setArchiveId(input.archiveId());
        task.setCraftType(archive == null ? null : archive.getCraftType());
        task.setInputUrl(reference == null ? null : reference.getUrl());
        task.setInputSha256(reference == null ? null : reference.getSha256());
        task.setRequestJson(taskManager.json(input));
        return taskManager.submit(task, null, this::runGenerate);
    }

    public Long startTts(Long userId, AiTtsRequest input) {
        AiTask task = new AiTask();
        task.setUserId(userId);
        task.setTaskType("TTS");
        task.setProvider(mediaProvider.name());
        task.setModel(properties.getTtsModel());
        task.setPromptVersion(1);
        task.setRequestJson(taskManager.json(input));
        return taskManager.submit(task, null, this::runTts);
    }

    public void retry(Long userId, Long taskId) {
        AiTask task = taskManager.ownedTask(taskId, userId);
        switch (task.getTaskType()) {
            case "REVIEW" -> reviewService.retry(userId, taskId);
            case "RECOGNIZE" -> recognizeService.retry(userId, taskId);
            case "BREAKDOWN" -> taskManager.retry(userId, taskId, this::runBreakdown);
            case "GENERATE" -> taskManager.retry(userId, taskId, this::runGenerate);
            case "TTS" -> taskManager.retry(userId, taskId, this::runTts);
            default -> throw new BizException("该任务类型不支持重试");
        }
    }

    private void runBreakdown(Long taskId) {
        AiTask task = null;
        long started = System.currentTimeMillis();
        try {
            task = taskManager.running(taskId);
            BreakdownRequest request = taskManager.readJson(task.getRequestJson(), BreakdownRequest.class);
            FileAsset video = storageService.requireOwned(request.fileId(), task.getUserId());
            if (video.getMime() == null || !video.getMime().startsWith("video/")) {
                throw new BizException("拆招输入不是视频文件");
            }
            List<VideoFrameExtractor.Frame> extracted = frameExtractor.extract(storageService.read(video));
            List<AiProvider.AiImageInput> images = new ArrayList<>();
            List<AiBreakdownResult.Frame> frames = new ArrayList<>();
            for (VideoFrameExtractor.Frame frame : extracted) {
                images.add(new AiProvider.AiImageInput(Base64.getEncoder().encodeToString(frame.jpeg()), "image/jpeg"));
                FileAsset saved = storageService.storeGeneratedImage(frame.jpeg(), task.getUserId());
                frames.add(new AiBreakdownResult.Frame(frame.index(), frame.seconds(),
                        formatTime(frame.seconds()), saved.getUrl(), ""));
            }
            Archive archive = request.archiveId() == null ? null : archiveMapper.selectById(request.archiveId());
            String prompt = breakdownPrompt(archive, extracted.size());
            AiProvider.RecognizeOutput output = visionProvider.analyzeImages(prompt, images);
            AiBreakdownResult result = parseBreakdown(output.rawText(), frames);
            task.setDurationMs((int) (System.currentTimeMillis() - started));
            taskManager.completeSuccess(task, taskManager.json(result), output.rawText(), output.tokens());
        } catch (Exception ex) {
            log.error("AI 拆招任务 {} 失败", taskId, ex);
            if (task != null) {
                task.setDurationMs((int) (System.currentTimeMillis() - started));
            }
            taskManager.completeFailure(taskId, task, ex, true);
        }
    }

    private void runGenerate(Long taskId) {
        AiTask task = null;
        long started = System.currentTimeMillis();
        try {
            task = taskManager.running(taskId);
            AiGenerateRequest request = taskManager.readJson(task.getRequestJson(), AiGenerateRequest.class);
            FileAsset reference = request.referenceFileId() == null ? null
                    : storageService.requireOwned(request.referenceFileId(), task.getUserId());
            Archive archive = request.archiveId() == null ? null : archiveMapper.selectById(request.archiveId());
            String providerPrompt = archive == null ? request.prompt()
                    : "参考非遗档案“" + archive.getName() + "”，门类：" + archive.getCraftType()
                    + "。在尊重该门类真实工艺特征的前提下生成纹样。用户需求：" + request.prompt();
            AiMediaProvider.GeneratedImage generated = mediaProvider.generateImage(providerPrompt,
                    reference == null ? null : storageService.read(reference),
                    reference == null ? null : reference.getMime());
            FileAsset output = storageService.storeGeneratedImage(generated.bytes(), task.getUserId());
            AiGenerateResult result = new AiGenerateResult(output.getId(), output.getUrl(), request.prompt(),
                    generated.revisedPrompt());
            task.setDurationMs((int) (System.currentTimeMillis() - started));
            taskManager.completeSuccess(task, taskManager.json(result), generated.revisedPrompt(), generated.tokens());
        } catch (Exception ex) {
            log.error("AI 生纹任务 {} 失败", taskId, ex);
            if (task != null) {
                task.setDurationMs((int) (System.currentTimeMillis() - started));
            }
            taskManager.completeFailure(taskId, task, ex, true);
        }
    }

    private void runTts(Long taskId) {
        AiTask task = null;
        long started = System.currentTimeMillis();
        try {
            task = taskManager.running(taskId);
            AiTtsRequest request = taskManager.readJson(task.getRequestJson(), AiTtsRequest.class);
            AiMediaProvider.GeneratedAudio audio = mediaProvider.synthesize(request.text(), request.voice());
            FileAsset output = storageService.storeGeneratedAudio(audio.bytes(), task.getUserId());
            AiTtsResult result = new AiTtsResult(output.getId(), output.getUrl(), output.getMime());
            task.setDurationMs((int) (System.currentTimeMillis() - started));
            taskManager.completeSuccess(task, taskManager.json(result), "音频已持久化：" + output.getUrl(), null);
        } catch (Exception ex) {
            log.error("TTS 任务 {} 失败", taskId, ex);
            if (task != null) {
                task.setDurationMs((int) (System.currentTimeMillis() - started));
            }
            taskManager.completeFailure(taskId, task, ex, true);
        }
    }

    private AiBreakdownResult parseBreakdown(String raw, List<AiBreakdownResult.Frame> frames) {
        try {
            int start = raw == null ? -1 : raw.indexOf('{');
            int end = raw == null ? -1 : raw.lastIndexOf('}');
            if (start < 0 || end <= start) {
                throw new AiException("拆招模型未返回 JSON 对象");
            }
            JsonNode root = objectMapper.readTree(raw.substring(start, end + 1));
            List<AiBreakdownResult.Frame> described = new ArrayList<>();
            for (AiBreakdownResult.Frame frame : frames) {
                String description = "";
                for (JsonNode node : root.path("frames")) {
                    if (node.path("index").asInt() == frame.index()) {
                        description = node.path("description").asText("");
                        break;
                    }
                }
                described.add(new AiBreakdownResult.Frame(frame.index(), frame.seconds(), frame.time(),
                        frame.imageUrl(), description));
            }
            List<AiBreakdownResult.Step> steps = new ArrayList<>();
            int seq = 1;
            for (JsonNode node : root.path("steps")) {
                String title = node.path("title").asText("").trim();
                String content = node.path("content").asText("").trim();
                if (!title.isEmpty() && !content.isEmpty()) {
                    steps.add(new AiBreakdownResult.Step(seq++, title, content));
                }
            }
            if (steps.isEmpty()) {
                throw new AiException("拆招模型未给出有效步骤");
            }
            String narration = root.path("narrationText").asText("").trim();
            if (narration.isEmpty()) {
                narration = String.join("\n", steps.stream().map(s -> s.title() + "。" + s.content()).toList());
            }
            return new AiBreakdownResult(described, steps, narration);
        } catch (AiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiException("拆招模型返回了无法解析的结果", ex);
        }
    }

    private String breakdownPrompt(Archive archive, int frameCount) {
        String context = archive == null ? "未指定档案" : archive.getName() + "（" + archive.getCraftType() + "）";
        return "你是非遗技艺动作拆解老师。参考档案：" + context + "。按输入顺序分析 " + frameCount
                + " 张从同一段操作视频每 5 秒抽取的画面，识别真实可见动作，不要编造未出现的工具或步骤。"
                + "严格只输出 JSON：{\"frames\":[{\"index\":1,\"description\":\"该帧动作与手部要点\"}],"
                + "\"steps\":[{\"title\":\"步骤名\",\"content\":\"可执行操作说明\"}],"
                + "\"narrationText\":\"适合中文语音朗读的完整讲解\"}。frames.index 从 1 开始且不得超过 "
                + frameCount + "，steps 至少 1 步，narrationText 不超过 1500 字。";
    }

    private AiTask visionTask(Long userId, String type) {
        AiTask task = new AiTask();
        task.setUserId(userId);
        task.setTaskType(type);
        task.setProvider(visionProvider.name());
        task.setModel(properties.getModel());
        task.setPromptVersion(1);
        return task;
    }

    private Archive requireArchive(Long archiveId) {
        if (archiveId == null) {
            return null;
        }
        Archive archive = archiveMapper.selectById(archiveId);
        if (archive == null) {
            throw new BizException(404, "参考档案不存在");
        }
        return archive;
    }

    private String formatTime(int seconds) {
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }

    private record BreakdownRequest(Long fileId, Long archiveId) {
    }
}
