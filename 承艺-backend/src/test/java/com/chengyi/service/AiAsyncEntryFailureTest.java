package com.chengyi.service;

import com.chengyi.ai.AiMediaProvider;
import com.chengyi.ai.AiProperties;
import com.chengyi.ai.AiProvider;
import com.chengyi.ai.VideoFrameExtractor;
import com.chengyi.mapper.ArchiveMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiAsyncEntryFailureTest {

    @Mock private AiTaskManager taskManager;
    @Mock private StorageService storageService;
    @Mock private AiProvider aiProvider;
    @Mock private AiProperties properties;
    @Mock private ArchiveMapper archiveMapper;
    @Mock private ObjectMapper objectMapper;
    @Mock private AiReviewService reviewService;
    @Mock private AiRecognizeService recognizeService;
    @Mock private AiMediaProvider mediaProvider;
    @Mock private VideoFrameExtractor frameExtractor;

    @Test
    void recognizeRunningFailureIsSettledByTaskId() {
        AiRecognizeService service = new AiRecognizeService(storageService, aiProvider, properties,
                archiveMapper, objectMapper, taskManager);
        when(taskManager.running(31L)).thenThrow(new IllegalStateException("database unavailable"));

        ReflectionTestUtils.invokeMethod(service, "run", 31L);

        verify(taskManager).completeFailure(eq(31L), isNull(), any(Throwable.class), eq(true));
    }

    @ParameterizedTest
    @ValueSource(strings = {"runBreakdown", "runGenerate", "runTts"})
    void studioRunningFailureIsSettledByTaskId(String method) {
        AiStudioService service = new AiStudioService(taskManager, reviewService, recognizeService,
                storageService, archiveMapper, aiProvider, mediaProvider, frameExtractor,
                properties, objectMapper);
        when(taskManager.running(32L)).thenThrow(new IllegalStateException("database unavailable"));

        ReflectionTestUtils.invokeMethod(service, method, 32L);

        verify(taskManager).completeFailure(eq(32L), isNull(), any(Throwable.class), eq(true));
    }
}
