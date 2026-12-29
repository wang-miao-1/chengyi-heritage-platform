package com.chengyi.ratelimit;

import com.chengyi.common.BizException;
import com.chengyi.controller.AiController;
import com.chengyi.controller.AiRecognizeController;
import com.chengyi.controller.AiStudioController;
import com.chengyi.dto.AiGenerateRequest;
import com.chengyi.dto.AiTtsRequest;
import com.chengyi.security.CurrentUser;
import com.chengyi.security.UserContext;
import jakarta.validation.Validation;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RateLimitAspectTest {

    @Mock private StringRedisTemplate redisTemplate;
    @Mock private ProceedingJoinPoint joinPoint;
    @Mock private RateLimit rateLimit;

    private RateLimitAspect aspect;

    @BeforeEach
    void setUp() {
        RateLimitProperties properties = new RateLimitProperties();
        aspect = new RateLimitAspect(redisTemplate, properties);
        UserContext.set(new CurrentUser(42L, "LEARNER"));
        lenient().when(rateLimit.value()).thenReturn("recognize");
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void configurationRejectsZeroLimitAndWindow() {
        RateLimitProperties properties = new RateLimitProperties();
        properties.setLimit(0);
        properties.setWindowSeconds(0);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertEquals(2, factory.getValidator().validate(properties).size());
        }
    }

    @Test
    void allowedCallUsesUserInterfaceAndWindowKey() throws Throwable {
        when(redisTemplate.execute(any(), anyList(), any())).thenReturn(10L);
        when(joinPoint.proceed()).thenReturn("accepted");

        Object result = aspect.around(joinPoint, rateLimit);

        assertEquals("accepted", result);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> keys = ArgumentCaptor.forClass(List.class);
        verify(redisTemplate).execute(any(), keys.capture(), eq("60000"));
        assertEquals(1, keys.getValue().size());
        assertTrue(keys.getValue().get(0).matches("rate_limit:ai:recognize:42:\\d+"));
    }

    @Test
    void exhaustedWindowRejectsWithoutEnteringAiService() throws Throwable {
        when(redisTemplate.execute(any(), anyList(), any())).thenReturn(11L);

        BizException error = assertThrows(BizException.class, () -> aspect.around(joinPoint, rateLimit));

        assertEquals(429, error.getCode());
        verify(joinPoint, never()).proceed();
    }

    @Test
    void redisFailureIsServiceUnavailableNotFailOpen() throws Throwable {
        when(redisTemplate.execute(any(), anyList(), any())).thenThrow(new IllegalStateException("redis down"));

        BizException error = assertThrows(BizException.class, () -> aspect.around(joinPoint, rateLimit));

        assertEquals(503, error.getCode());
        verify(joinPoint, never()).proceed();
    }

    @Test
    void onlyFiveNewTaskEndpointsAreAnnotated() throws NoSuchMethodException {
        assertTrue(AiController.class.getDeclaredMethod("start", Long.class)
                .isAnnotationPresent(RateLimit.class));
        assertTrue(AiRecognizeController.class.getDeclaredMethod("recognize", MultipartFile.class, Long.class)
                .isAnnotationPresent(RateLimit.class));
        assertTrue(AiStudioController.class.getDeclaredMethod("analyzeVideo", MultipartFile.class, Long.class)
                .isAnnotationPresent(RateLimit.class));
        assertTrue(AiStudioController.class.getDeclaredMethod("generate", AiGenerateRequest.class)
                .isAnnotationPresent(RateLimit.class));
        assertTrue(AiStudioController.class.getDeclaredMethod("tts", AiTtsRequest.class)
                .isAnnotationPresent(RateLimit.class));
        assertFalse(AiController.class.getDeclaredMethod("task", Long.class)
                .isAnnotationPresent(RateLimit.class));
        assertFalse(AiController.class.getDeclaredMethod("retry", Long.class)
                .isAnnotationPresent(RateLimit.class));
    }

    @Test
    void anonymousCallIsUnauthorizedBeforeRedisAccess() {
        UserContext.clear();

        BizException error = assertThrows(BizException.class, () -> aspect.around(joinPoint, rateLimit));

        assertEquals(401, error.getCode());
        verify(redisTemplate, never()).execute(any(), anyList(), any());
    }
}
