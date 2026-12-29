package com.chengyi.ratelimit;

import com.chengyi.common.BizException;
import com.chengyi.security.CurrentUser;
import com.chengyi.security.UserContext;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.List;

@Aspect
@Component
public class RateLimitAspect {

    private static final RedisScript<Long> INCREMENT_SCRIPT = new DefaultRedisScript<>(
            "local count = redis.call('INCR', KEYS[1]) "
                    + "if count == 1 then redis.call('PEXPIRE', KEYS[1], ARGV[1]) end "
                    + "return count", Long.class);

    private final StringRedisTemplate redisTemplate;
    private final RateLimitProperties properties;

    public RateLimitAspect(StringRedisTemplate redisTemplate, RateLimitProperties properties) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
    }

    @Around("@annotation(rateLimit)")
    public Object around(ProceedingJoinPoint joinPoint, RateLimit rateLimit) throws Throwable {
        CurrentUser user = UserContext.require();
        long windowMillis = properties.getWindowSeconds() * 1000;
        long window = System.currentTimeMillis() / windowMillis;
        String key = "rate_limit:ai:" + rateLimit.value() + ":" + user.id() + ":" + window;
        Long count;
        try {
            count = redisTemplate.execute(INCREMENT_SCRIPT, List.of(key), String.valueOf(windowMillis));
        } catch (RuntimeException ex) {
            throw new BizException(503, "AI 限流服务暂不可用，请稍后重试");
        }
        if (count == null) {
            throw new BizException(503, "AI 限流服务暂不可用，请稍后重试");
        }
        if (count > properties.getLimit()) {
            throw new BizException(429, "调用过于频繁，请稍后再试");
        }
        return joinPoint.proceed();
    }
}
