package com.chengyi.service;

import com.chengyi.common.BizException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SmsVerificationServiceTest {

    private StringRedisTemplate redis;
    private ValueOperations<String, String> values;
    private SmsVerificationService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        values = mock(ValueOperations.class);
        RestClient.Builder builder = mock(RestClient.Builder.class);
        when(builder.build()).thenReturn(mock(RestClient.class));
        when(redis.opsForValue()).thenReturn(values);
        service = new SmsVerificationService(redis, builder, "", "");
    }

    @Test
    void verifiesAndConsumesValidCode() {
        when(values.increment("sms:attempts:LOGIN:13800000000")).thenReturn(1L);
        when(values.get("sms:code:LOGIN:13800000000")).thenReturn("123456");

        service.verify("13800000000", "LOGIN", "123456");

        verify(redis).delete("sms:code:LOGIN:13800000000");
        verify(redis).delete("sms:attempts:LOGIN:13800000000");
    }

    @Test
    void rejectsWrongCodeWithoutConsumingIt() {
        when(values.increment("sms:attempts:LOGIN:13800000000")).thenReturn(1L);
        when(values.get("sms:code:LOGIN:13800000000")).thenReturn("123456");

        assertThrows(BizException.class,
                () -> service.verify("13800000000", "LOGIN", "000000"));
        verify(redis, org.mockito.Mockito.never()).delete("sms:code:LOGIN:13800000000");
    }
}
