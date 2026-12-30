package com.chengyi.config;

import org.flywaydb.core.api.Location;
import org.springframework.boot.autoconfigure.flyway.FlywayConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;

/**
 * FlywayConfig —— 解决 MySQL/PostgreSQL 迁移目录嵌套冲突
 * 仓库中 MySQL 脚本在 classpath:db/migration/*.sql，PostgreSQL 脚本在子目录 db/migration/postgresql/。
 * Flyway 默认递归扫描子目录会导致 V1 版本号冲突；当配置指向 classpath:db/migration 时，
 * 这里仅提取顶层 *.sql 到临时目录供 Flyway 执行，不影响 PostgreSQL 模式与任何测试路径。
 */
@Configuration
public class FlywayConfig {

    @Bean
    public FlywayConfigurationCustomizer mysqlTopLevelFlywayCustomizer() {
        return configuration -> {
            Location[] locations = configuration.getLocations();
            if (locations == null || locations.length != 1) {
                return;
            }
            String descriptor = locations[0].getDescriptor();
            if (!"classpath:db/migration".equals(descriptor)) {
                return;
            }
            try {
                PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
                // 单层通配符 *.sql 仅匹配 db/migration 顶层，不包含 postgresql/ 子目录
                Resource[] resources = resolver.getResources("classpath:db/migration/*.sql");
                if (resources.length == 0) {
                    return;
                }
                Path tempDir = Files.createTempDirectory("chengyi-flyway-mysql-");
                tempDir.toFile().deleteOnExit();
                Arrays.stream(resources).forEach(resource -> copyResource(resource, tempDir));
                configuration.locations("filesystem:" + tempDir.toAbsolutePath());
            } catch (IOException ex) {
                throw new IllegalStateException("准备 MySQL Flyway 迁移脚本失败", ex);
            }
        };
    }

    private void copyResource(Resource resource, Path tempDir) {
        String filename = resource.getFilename();
        if (filename == null || filename.isBlank()) {
            return;
        }
        Path target = tempDir.resolve(filename);
        try (InputStream input = resource.getInputStream()) {
            Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
            target.toFile().deleteOnExit();
        } catch (IOException ex) {
            throw new IllegalStateException("复制迁移脚本失败：" + filename, ex);
        }
    }
}
