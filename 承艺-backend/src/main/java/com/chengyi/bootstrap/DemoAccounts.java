package com.chengyi.bootstrap;

import java.security.SecureRandom;
import java.util.List;

/**
 * DemoAccounts —— 演示账号清单
 * 作用：demo profile 的账号初始化与登录页「一键填入」共用同一份数据，避免前后端各自写死一套号码。
 * 密码不在源码中出现：可用环境变量 DEMO_ACCOUNT_PASSWORD 统一指定，未设置时每次启动随机生成，
 * 并打印到后端日志，登录页通过 /auth/demo-accounts 读取同一份内存值。
 */
public final class DemoAccounts {

    public record Seed(String phone, String password, String nickname, String role) {
    }

    /** 去掉易混淆字符（0/O/1/l/I）的密码字符集 */
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
    private static final int PASSWORD_LENGTH = 12;
    private static final SecureRandom RANDOM = new SecureRandom();

    public static final List<Seed> SEEDS = List.of(
            new Seed("13800000000", password(), "平台管理员", "ADMIN"),
            new Seed("13800000001", password(), "剪纸传承人", "MASTER"),
            new Seed("13800000002", password(), "体验学员", "LEARNER")
    );

    private static String password() {
        String envPassword = resolveEnv("DEMO_ACCOUNT_PASSWORD");
        if (envPassword != null && !envPassword.isBlank()) {
            return envPassword.trim();
        }
        StringBuilder builder = new StringBuilder(PASSWORD_LENGTH);
        for (int i = 0; i < PASSWORD_LENGTH; i++) {
            builder.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return builder.toString();
    }

    private static String resolveEnv(String key) {
        String prop = System.getProperty(key);
        if (prop != null && !prop.isBlank()) {
            return prop;
        }
        return System.getenv(key);
    }

    private DemoAccounts() {
    }
}
