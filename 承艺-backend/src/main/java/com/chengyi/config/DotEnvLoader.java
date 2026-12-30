package com.chengyi.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/**
 * DotEnvLoader —— 轻量级纯 Java .env 文件自动加载器
 * 启动前依次查找 ./.env、../.env、./承艺-backend/.env。
 * 仅在系统环境变量与 JVM System Property 均未设置时注入，不打印任何变量值以防密钥泄露。
 */
public final class DotEnvLoader {

    private static final List<String> CANDIDATES = List.of(
            ".env",
            "../.env",
            "承艺-backend/.env"
    );

    private DotEnvLoader() {
    }

    public static void load() {
        for (String candidate : CANDIDATES) {
            Path path = Paths.get(candidate).toAbsolutePath().normalize();
            if (!Files.isRegularFile(path)) {
                continue;
            }
            int loaded = applyFile(path);
            System.out.println("[DotEnv] 已加载 " + path + "（注入 " + loaded + " 项配置）");
            return;
        }
    }

    private static int applyFile(Path path) {
        int loaded = 0;
        try {
            List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
            for (String rawLine : lines) {
                String line = rawLine.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                if (line.startsWith("export ")) {
                    line = line.substring(7).trim();
                }
                int eq = line.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String key = line.substring(0, eq).trim();
                if (key.isEmpty()) {
                    continue;
                }
                String value = stripQuotes(line.substring(eq + 1).trim());
                if (System.getenv(key) == null && System.getProperty(key) == null) {
                    System.setProperty(key, value);
                    loaded++;
                }
            }
        } catch (IOException ex) {
            System.err.println("[DotEnv] 读取 " + path + " 失败：" + ex.getMessage());
        }
        return loaded;
    }

    private static String stripQuotes(String value) {
        if (value.length() >= 2) {
            char first = value.charAt(0);
            char last = value.charAt(value.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                return value.substring(1, value.length() - 1);
            }
        }
        return value;
    }
}
