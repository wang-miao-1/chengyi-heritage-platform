package com.chengyi.service;

import com.chengyi.common.BizException;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 登录失败次数限制：单实例内存滑动窗口，防止暴力猜解。
 * 不依赖 Redis，Redis 故障时不影响登录；多实例部署时各实例独立计数。
 */
@Component
public class LoginAttemptLimiter {

    private static final int MAX_ATTEMPTS = 10;
    private static final long WINDOW_MILLIS = 10 * 60 * 1000L;
    private static final int MAX_ENTRIES = 10_000;

    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    /** 登录前检查：窗口内失败次数达到上限时拒绝，并给出明确等待提示。 */
    public void check(String phone) {
        if (phone == null || phone.isBlank()) {
            return;
        }
        Window window = windows.get(phone);
        if (window == null) {
            return;
        }
        if (window.isExpired(System.currentTimeMillis())) {
            windows.remove(phone, window);
            return;
        }
        if (window.count.get() >= MAX_ATTEMPTS) {
            throw new BizException(429, "登录尝试过于频繁，请 10 分钟后再试");
        }
    }

    public void recordFailure(String phone) {
        if (phone == null || phone.isBlank()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (windows.size() >= MAX_ENTRIES) {
            windows.entrySet().removeIf(entry -> entry.getValue().isExpired(now));
        }
        windows.compute(phone, (key, existing) ->
                existing == null || existing.isExpired(now) ? new Window(now) : existing.increment());
    }

    public void reset(String phone) {
        if (phone != null) {
            windows.remove(phone);
        }
    }

    private static final class Window {
        private final long start;
        private final AtomicInteger count;

        private Window(long start) {
            this(start, new AtomicInteger(1));
        }

        private Window(long start, AtomicInteger count) {
            this.start = start;
            this.count = count;
        }

        private Window increment() {
            count.incrementAndGet();
            return this;
        }

        private boolean isExpired(long now) {
            return now - start > WINDOW_MILLIS;
        }
    }
}
