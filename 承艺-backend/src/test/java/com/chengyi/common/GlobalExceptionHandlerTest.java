package com.chengyi.common;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void rateLimitAndRedisFailuresKeepTheirHttpStatus() {
        assertEquals(429, handler.handleBiz(new BizException(429, "调用频繁")).getStatusCode().value());
        assertEquals(503, handler.handleBiz(new BizException(503, "限流服务不可用")).getStatusCode().value());
    }

    @Test
    void nonPhoneUniqueConflictDoesNotReportPhoneNumber() {
        ResponseEntity<Result<Void>> response = handler.handleDuplicate(
                new DuplicateKeyException("Duplicate entry '9-POST-1' for key 'uk_user_target'"));

        assertEquals(409, response.getStatusCode().value());
        assertEquals("数据已存在，请勿重复提交", response.getBody().getMessage());
    }

    @Test
    void phoneUniqueConflictKeepsSpecificMessage() {
        ResponseEntity<Result<Void>> response = handler.handleDuplicate(
                new DuplicateKeyException("Duplicate entry '13800000000' for key 'user.phone'"));

        assertEquals("该手机号已被注册", response.getBody().getMessage());
    }
}
