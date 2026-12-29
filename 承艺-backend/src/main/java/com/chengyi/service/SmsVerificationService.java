package com.chengyi.service;

import com.chengyi.common.BizException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Map;

/**
 * 短信验证码服务：Redis 保存短期验证码，真实短信由可配置服务商 Webhook 发送。
 * 未配置服务商时明确失败，不提供固定验证码或控制台验证码后门。
 */
@Service
public class SmsVerificationService {

    private static final Duration CODE_TTL = Duration.ofMinutes(5);
    private static final Duration SEND_INTERVAL = Duration.ofSeconds(60);
    private static final int MAX_VERIFY_ATTEMPTS = 5;
    private static final int DAILY_SEND_LIMIT = 20;

    private final StringRedisTemplate redis;
    private final RestClient restClient;
    private final String providerUrl;
    private final String providerToken;
    private final SecureRandom random = new SecureRandom();

    public SmsVerificationService(StringRedisTemplate redis,
                                  RestClient.Builder restClientBuilder,
                                  @Value("${app.sms.provider-url:}") String providerUrl,
                                  @Value("${app.sms.provider-token:}") String providerToken) {
        this.redis = redis;
        this.restClient = restClientBuilder.build();
        this.providerUrl = providerUrl;
        this.providerToken = providerToken;
    }

    public void send(String phone, String purpose) {
        if (providerUrl.isBlank()) {
            throw new BizException(503, "短信服务尚未配置，请使用密码登录");
        }
        String namespace = namespace(phone, purpose);
        try {
            Boolean intervalPassed = redis.opsForValue().setIfAbsent(
                    "sms:interval:" + namespace, "1", SEND_INTERVAL);
            if (!Boolean.TRUE.equals(intervalPassed)) {
                throw new BizException(429, "验证码发送过于频繁，请稍后再试");
            }

            String dailyKey = "sms:daily:" + namespace + ":" + LocalDate.now();
            Long sent = redis.opsForValue().increment(dailyKey);
            if (sent != null && sent == 1L) {
                redis.expire(dailyKey, Duration.ofDays(1));
            }
            if (sent != null && sent > DAILY_SEND_LIMIT) {
                throw new BizException(429, "今日验证码发送次数已达上限");
            }

            String code = String.format("%06d", random.nextInt(1_000_000));
            redis.opsForValue().set("sms:code:" + namespace, code, CODE_TTL);
            redis.delete("sms:attempts:" + namespace);
            dispatch(phone, purpose, code);
        } catch (DataAccessException ex) {
            throw new BizException(503, "验证码服务暂时不可用，请稍后重试");
        }
    }

    public void verify(String phone, String purpose, String code) {
        String namespace = namespace(phone, purpose);
        try {
            String attemptsKey = "sms:attempts:" + namespace;
            Long attempts = redis.opsForValue().increment(attemptsKey);
            if (attempts != null && attempts == 1L) {
                redis.expire(attemptsKey, CODE_TTL);
            }
            if (attempts != null && attempts > MAX_VERIFY_ATTEMPTS) {
                redis.delete("sms:code:" + namespace);
                throw new BizException(429, "验证码错误次数过多，请重新获取");
            }
            String expected = redis.opsForValue().get("sms:code:" + namespace);
            if (expected == null) {
                throw new BizException("验证码已过期，请重新获取");
            }
            if (!expected.equals(code)) {
                throw new BizException("验证码不正确");
            }
            redis.delete("sms:code:" + namespace);
            redis.delete(attemptsKey);
            redis.delete("sms:interval:" + namespace);
        } catch (DataAccessException ex) {
            throw new BizException(503, "验证码校验服务暂时不可用");
        }
    }

    private void dispatch(String phone, String purpose, String code) {
        try {
            RestClient.RequestBodySpec request = restClient.post()
                    .uri(providerUrl)
                    .contentType(MediaType.APPLICATION_JSON);
            if (!providerToken.isBlank()) {
                request.header("Authorization", "Bearer " + providerToken);
            }
            request.body(Map.of(
                            "phone", phone,
                            "purpose", purpose,
                            "code", code,
                            "expiresInSeconds", CODE_TTL.toSeconds()))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException ex) {
            throw new BizException(502, "短信发送失败，请稍后重试");
        }
    }

    private String namespace(String phone, String purpose) {
        return purpose + ":" + phone;
    }
}
