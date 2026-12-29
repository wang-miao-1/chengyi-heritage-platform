package com.chengyi.bootstrap;

import java.util.List;

/**
 * DemoAccounts —— 演示账号清单
 * 作用：demo profile 的账号初始化与登录页「一键填入」共用同一份数据，避免前后端各自写死一套号码
 */
public final class DemoAccounts {

    public record Seed(String phone, String password, String nickname, String role) {
    }

    public static final List<Seed> SEEDS = List.of(
            new Seed("13800000000", "admin123", "平台管理员", "ADMIN"),
            new Seed("13800000001", "master123", "剪纸传承人", "MASTER"),
            new Seed("13800000002", "learner123", "体验学员", "LEARNER")
    );

    private DemoAccounts() {
    }
}
