package com.chengyi.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.chengyi.ai.AiProperties;
import com.chengyi.ai.AiProvider;
import com.chengyi.ai.AiReviewInput;
import com.chengyi.ai.ReviewResult;
import com.chengyi.entity.AiTask;
import com.chengyi.entity.Archive;
import com.chengyi.entity.ArchiveStep;
import com.chengyi.entity.FileAsset;
import com.chengyi.entity.Work;
import com.chengyi.mapper.AiTaskMapper;
import com.chengyi.mapper.ArchiveMapper;
import com.chengyi.mapper.ArchiveStepMapper;
import com.chengyi.mapper.WorkMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiReviewServiceTest {

    @Mock private AiTaskMapper aiTaskMapper;
    @Mock private WorkMapper workMapper;
    @Mock private ArchiveMapper archiveMapper;
    @Mock private ArchiveStepMapper stepMapper;
    @Mock private StorageService storageService;
    @Mock private AiProvider aiProvider;
    @Mock private AiProperties aiProperties;
    @Mock private AiTaskManager taskManager;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private AiReviewService service;
    private Archive archive;
    private ArchiveStep step;
    private final List<AiTask> successfulTasks = new ArrayList<>();

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), Work.class);
        service = new AiReviewService(aiTaskMapper, workMapper, archiveMapper, stepMapper,
                storageService, aiProvider, aiProperties, taskManager);
        lenient().when(taskManager.json(any())).thenAnswer(invocation ->
                objectMapper.writeValueAsString(invocation.getArgument(0)));
        lenient().when(taskManager.readJson(anyString(), any(Class.class))).thenAnswer(invocation -> {
            String json = invocation.getArgument(0);
            Class<?> type = invocation.getArgument(1);
            return objectMapper.readValue(json, type);
        });
    }

    @Test
    void runningFailureIsSettledByTaskId() {
        when(taskManager.running(99L)).thenThrow(new IllegalStateException("database unavailable"));

        ReflectionTestUtils.invokeMethod(service, "run", 99L);

        verify(taskManager).completeFailure(eq(99L), isNull(), any(Throwable.class), eq(true));
    }

    @Test
    void reviewResultUsesDirectedWorkUpdateOnly() throws Exception {
        stubModelRun();
        AiTask task = task(101L);

        run(task);

        ArgumentCaptor<Wrapper<Work>> wrapperCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(workMapper).update(isNull(), wrapperCaptor.capture());
        verify(workMapper, never()).updateById(any(Work.class));
        LambdaUpdateWrapper<Work> update = (LambdaUpdateWrapper<Work>) wrapperCaptor.getValue();
        assertTrue(update.getParamNameValuePairs().containsValue(88));
        assertTrue(update.getParamNameValuePairs().containsValue(101L));
        assertTrue(update.getParamNameValuePairs().containsValue("建议一；建议二"));
        assertNull(taskWork().getAiScore());
        assertNull(taskWork().getAiAdvice());
        assertEquals("PENDING", taskWork().getStatus());
    }

    @Test
    void replayKeyIncludesNormalizedArchiveNameAndStepTitles() throws Exception {
        stubModelRun();

        AiTask first = task(201L);
        run(first);
        assertEquals(64, contextHash(first).length());

        AiTask sameContext = task(202L);
        run(sameContext);
        assertEquals("replay", sameContext.getProvider());
        verify(aiProvider, times(1)).review(any(AiReviewInput.class));

        archive.setName("改名后的档案");
        AiTask changedArchiveName = task(203L);
        run(changedArchiveName);
        assertFalse("replay".equals(changedArchiveName.getProvider()));
        verify(aiProvider, times(2)).review(any(AiReviewInput.class));

        archive.setName("剪纸档案");
        step.setTitle("改刀");
        AiTask changedSteps = task(204L);
        run(changedSteps);
        assertFalse("replay".equals(changedSteps.getProvider()));
        verify(aiProvider, times(3)).review(any(AiReviewInput.class));
    }

    private void stubModelRun() {
        Work work = taskWork();
        work.setId(9L);
        work.setUserId(7L);
        work.setImageFileId(3L);
        work.setStatus("PENDING");

        archive = new Archive();
        archive.setId(5L);
        archive.setName("剪纸档案");
        archive.setCraftType("剪纸");
        step = new ArchiveStep();
        step.setArchiveId(5L);
        step.setSeq(1);
        step.setTitle("折纸");

        FileAsset asset = new FileAsset();
        asset.setId(3L);
        asset.setSha256("a".repeat(64));

        when(workMapper.selectById(9L)).thenReturn(work);
        when(archiveMapper.selectById(5L)).thenReturn(archive);
        when(stepMapper.selectList(any())).thenAnswer(invocation -> List.of(step));
        when(storageService.get(3L)).thenReturn(asset);
        when(storageService.read(asset)).thenReturn(new byte[]{1, 2, 3});
        when(aiTaskMapper.selectList(any())).thenAnswer(invocation -> successfulTasks.stream()
                .filter(task -> AiTaskManager.SUCCESS.equals(task.getStatus())).toList());
        when(aiProvider.review(any(AiReviewInput.class))).thenReturn(
                new AiProvider.AiReviewOutput(result(), "{\"score\":88}", 20));
        doAnswer(invocation -> {
            AiTask completed = invocation.getArgument(0);
            completed.setStatus(AiTaskManager.SUCCESS);
            completed.setResultJson(invocation.getArgument(1));
            successfulTasks.add(completed);
            return null;
        }).when(taskManager).completeSuccess(any(AiTask.class), anyString(), any(), any());
    }

    private Work taskWork;

    private Work taskWork() {
        if (taskWork == null) {
            taskWork = new Work();
        }
        return taskWork;
    }

    private AiTask task(long id) throws Exception {
        AiTask task = new AiTask();
        task.setId(id);
        task.setUserId(7L);
        task.setWorkId(9L);
        task.setArchiveId(5L);
        task.setCraftType("剪纸");
        task.setPromptVersion(5);
        task.setStatus(AiTaskManager.PENDING);
        task.setRequestJson(objectMapper.writeValueAsString(new RequestSnapshot(9L)));
        when(taskManager.running(id)).thenReturn(task);
        return task;
    }

    private void run(AiTask task) {
        ReflectionTestUtils.invokeMethod(service, "run", task.getId());
    }

    private String contextHash(AiTask task) throws Exception {
        return objectMapper.readTree(task.getRequestJson()).path("promptContextSha256").asText();
    }

    private ReviewResult result() {
        return new ReviewResult(88, new ReviewResult.Dimension(22, 22, 26, 18), "剪纸", 0.9,
                true, 90, "", List.of(), List.of("建议一", "建议二"));
    }

    private record RequestSnapshot(Long workId) {
    }
}
