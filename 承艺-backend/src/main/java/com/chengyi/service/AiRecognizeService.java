package com.chengyi.service;

import com.chengyi.ai.AiException;
import com.chengyi.ai.AiProperties;
import com.chengyi.ai.AiProvider;
import com.chengyi.ai.ImageCompressor;
import com.chengyi.common.BizException;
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

/** AI 识艺异步任务，识别类别、材质、置信度与简述。 */
@Slf4j
@Service
public class AiRecognizeService {

    private final StorageService storageService;
    private final AiProvider aiProvider;
    private final AiProperties properties;
    private final ArchiveMapper archiveMapper;
    private final ObjectMapper objectMapper;
    private final AiTaskManager taskManager;

    public AiRecognizeService(StorageService storageService, AiProvider aiProvider, AiProperties properties,
                              ArchiveMapper archiveMapper, ObjectMapper objectMapper, AiTaskManager taskManager) {
        this.storageService = storageService;
        this.aiProvider = aiProvider;
        this.properties = properties;
        this.archiveMapper = archiveMapper;
        this.objectMapper = objectMapper;
        this.taskManager = taskManager;
    }

    public Long start(Long userId, FileAsset asset, Long archiveId) {
        storageService.requireOwned(asset.getId(), userId);
        Archive archive = archiveId == null ? null : archiveMapper.selectById(archiveId);
        if (archiveId != null && archive == null) {
            throw new BizException(404, "参考档案不存在");
        }
        AiTask task = baseTask(userId, "RECOGNIZE");
        task.setArchiveId(archiveId);
        task.setCraftType(archive == null ? null : archive.getCraftType());
        task.setInputUrl(asset.getUrl());
        task.setInputSha256(asset.getSha256());
        task.setRequestJson(taskManager.json(new RecognizeRequest(asset.getId(), archiveId,
                archive == null ? null : archive.getName())));
        return taskManager.submit(task, null, this::run);
    }

    public void retry(Long userId, Long taskId) {
        taskManager.retry(userId, taskId, this::run);
    }

    private void run(Long taskId) {
        AiTask task = null;
        long started = System.currentTimeMillis();
        try {
            task = taskManager.running(taskId);
            RecognizeRequest request = taskManager.readJson(task.getRequestJson(), RecognizeRequest.class);
            FileAsset asset = storageService.requireOwned(request.fileId(), task.getUserId());
            String base64 = Base64.getEncoder().encodeToString(
                    ImageCompressor.compress(storageService.read(asset)));
            AiProvider.RecognizeOutput output = aiProvider.recognize(base64, "image/jpeg", request.archiveName());
            RecognizeResult result = parseResult(output.rawText());
            task.setDurationMs((int) (System.currentTimeMillis() - started));
            taskManager.completeSuccess(task, taskManager.json(result), output.rawText(), output.tokens());
        } catch (Exception ex) {
            log.error("AI 识艺任务 {} 失败", taskId, ex);
            if (task != null) {
                task.setDurationMs((int) (System.currentTimeMillis() - started));
            }
            taskManager.completeFailure(taskId, task, ex, true);
        }
    }

    private RecognizeResult parseResult(String rawText) {
        try {
            int start = rawText == null ? -1 : rawText.indexOf('{');
            int end = rawText == null ? -1 : rawText.lastIndexOf('}');
            if (start < 0 || end <= start) {
                throw new AiException("识艺模型未返回 JSON 对象");
            }
            JsonNode node = objectMapper.readTree(rawText.substring(start, end + 1));
            String craftType = node.path("craftType").asText("").trim();
            if (craftType.isEmpty() || !node.path("confidence").isNumber()) {
                throw new AiException("识艺结果缺少 craftType 或 confidence");
            }
            double confidence = node.path("confidence").asDouble();
            if (confidence < 0 || confidence > 1) {
                throw new AiException("识艺 confidence 必须在 0 到 1 之间");
            }
            List<String> materials = new ArrayList<>();
            for (JsonNode material : node.path("materials")) {
                if (!material.asText().isBlank()) {
                    materials.add(material.asText());
                }
            }
            return new RecognizeResult(craftType, confidence, materials, node.path("brief").asText(""));
        } catch (AiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiException("识艺模型返回了无法解析的结果", ex);
        }
    }

    private AiTask baseTask(Long userId, String type) {
        AiTask task = new AiTask();
        task.setUserId(userId);
        task.setTaskType(type);
        task.setProvider(aiProvider.name());
        task.setModel(properties.getModel());
        task.setPromptVersion(1);
        return task;
    }

    public record RecognizeResult(String craftType, double confidence, List<String> materials, String brief) {
    }

    private record RecognizeRequest(Long fileId, Long archiveId, String archiveName) {
    }
}
