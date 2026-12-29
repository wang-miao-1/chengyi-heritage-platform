package com.chengyi.service;

import com.chengyi.common.BizException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LoginAttemptLimiterTest {

    private final LoginAttemptLimiter limiter = new LoginAttemptLimiter();

    @Test
    void blocksLoginAfterTenFailures() {
        String phone = "13800000002";
        for (int i = 0; i < 10; i++) {
            limiter.check(phone);
            limiter.recordFailure(phone);
        }
        BizException error = assertThrows(BizException.class, () -> limiter.check(phone));
        assertEquals(429, error.getCode());
    }

    @Test
    void successResetsFailureWindow() {
        String phone = "13800000001";
        for (int i = 0; i < 9; i++) {
            limiter.recordFailure(phone);
        }
        limiter.check(phone);
        limiter.reset(phone);
        assertDoesNotThrow(() -> limiter.check(phone));
    }
}
