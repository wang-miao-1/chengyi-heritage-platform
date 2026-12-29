package com.chengyi.ai;

/** 串行调度匿名 Pollinations 请求，避免本地并发任务触发每 IP 45 秒限流。 */
final class DemoFreeRateLimiter {

    private static final long INTERVAL_MILLIS = 46_000;
    private static final Object TEXT_LOCK = new Object();
    private static final Object IMAGE_LOCK = new Object();
    private static long nextTextAt;
    private static long nextImageAt;

    private DemoFreeRateLimiter() {
    }

    static void awaitTextSlot() {
        synchronized (TEXT_LOCK) {
            nextTextAt = await(nextTextAt);
        }
    }

    static void awaitImageSlot() {
        synchronized (IMAGE_LOCK) {
            nextImageAt = await(nextImageAt);
        }
    }

    private static long await(long nextAllowedAt) {
        try {
            long waitMillis = nextAllowedAt - System.currentTimeMillis();
            if (waitMillis > 0) {
                Thread.sleep(waitMillis);
            }
            return System.currentTimeMillis() + INTERVAL_MILLIS;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiException("免费 AI 请求排队被中断", ex);
        }
    }
}
