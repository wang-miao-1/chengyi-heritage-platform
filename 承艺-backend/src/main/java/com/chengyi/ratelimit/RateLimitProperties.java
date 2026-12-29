package com.chengyi.ratelimit;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Validated
@Component
@ConfigurationProperties(prefix = "app.ai.rate-limit")
public class RateLimitProperties {

    @Min(value = 1, message = "AI 限流次数必须至少为 1")
    private int limit = 10;

    @Min(value = 1, message = "AI 限流窗口必须至少为 1 秒")
    private long windowSeconds = 60;

    public int getLimit() {
        return limit;
    }

    public void setLimit(int limit) {
        this.limit = limit;
    }

    public long getWindowSeconds() {
        return windowSeconds;
    }

    public void setWindowSeconds(long windowSeconds) {
        this.windowSeconds = windowSeconds;
    }
}
