package com.chengyi.migration;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PostgreSqlMigrationStaticTest {

    private static final Path MYSQL = Path.of("src/main/resources/db/migration");
    private static final Path POSTGRESQL = MYSQL.resolve("postgresql");
    private static final List<String> DESCRIPTIONS = List.of(
            "init", "user_align", "archive_module", "work_ai_module",
            "archive_cover_local", "ai_task_prompt_version", "full_module_tables",
            "auth_interaction_hardening", "learning_full", "ai_full",
            "master_booking_full", "content_operations_full", "rename_user_table", "archive_tags",
            "perf_indexes", "embroidery_covers", "course_cover_local",
            "course_craft_normalize", "archive_tag_backfill", "practice_work_link",
            "collection_search_extension", "notification_report_extension", "master_review_extension",
            "learning_certificate_extension", "course_assessment_extension", "content_appeal_extension",
            "learning_plan_extension", "public_curation_extension"
    );
    private static final Pattern FORBIDDEN_DIALECT = Pattern.compile(
            "`|(?i:\\b(?:TINYINT|MEDIUMTEXT|DATETIME|AUTO_INCREMENT|INFORMATION_SCHEMA)\\b"
                    + "|ON\\s+DUPLICATE\\s+KEY|ON\\s+UPDATE|ENGINE\\s*=|INSERT\\s+IGNORE"
                    + "|CREATE\\s+PROCEDURE|PREPARE\\s+\\w+)"
    );
    private static final Pattern UNQUOTED_USER = Pattern.compile(
            "(?i)(?<![\"A-Z0-9_])user(?![\"A-Z0-9_])"
    );

    @Test
    void fileNamesExactlyMirrorMysqlVersions() throws IOException {
        List<String> expected = new ArrayList<>();
        for (int version = 1; version <= DESCRIPTIONS.size(); version++) {
            expected.add("V" + version + "__" + DESCRIPTIONS.get(version - 1) + ".sql");
        }
        assertEquals(expected, fileNames(MYSQL));
        assertEquals(expected, fileNames(POSTGRESQL));
    }

    @Test
    void finalSchemaContainsEveryTableAndNamedConstraint() throws IOException {
        String sql = readAll();
        Set<String> tables = Pattern.compile("(?i)CREATE\\s+TABLE\\s+(\"user\"|[a-z_][a-z0-9_]*)")
                .matcher(sql)
                .results()
                .map(result -> result.group(1).replace("\"", "").toLowerCase())
                .collect(Collectors.toCollection(TreeSet::new));
        if (sql.contains("RENAME TO app_user")) {
            tables.remove("user");
            tables.add("app_user");
        }
        assertEquals(Set.of(
                "app_user", "archive", "work", "ai_task", "craft_category", "archive_step",
                "standard_work", "file_asset", "course", "course_chapter", "learning_progress",
                "master_application", "post", "comment", "like_record", "favorite_record",
                "booking_slot", "booking", "learning_note", "practice_submission", "learning_path",
                "learning_path_node", "ai_quota_daily", "master_practice", "operation_placement",
                "operation_config", "site_visit", "archive_tag",
                "favorite_folder", "search_history", "search_event", "notification", "content_report",
                "master_work_review", "learning_check_in", "course_certificate",
                "course_quiz", "quiz_question", "quiz_attempt", "quiz_attempt_answer", "wrong_question",
                "content_appeal", "learning_plan", "curated_collection", "curated_collection_item"
        ), tables);

        for (String constraint : List.of(
                "uk_user_course_chapter", "uk_ai_idempotency", "uk_booking_user_slot",
                "uk_master_practice_work", "uk_operation_config_key", "chk_booking_slot_time",
                "chk_booking_slot_capacity", "chk_booking_slot_booked", "chk_booking_status",
                "chk_practice_score", "uk_archive_tag_name", "chk_archive_tag_name_length"
        )) {
            assertTrue(sql.contains("CONSTRAINT " + constraint), "缺少约束 " + constraint);
        }
    }

    @Test
    void archiveTagV14DefinesPortableSchemaAndCsvFiltering() throws IOException {
        String mysql = Files.readString(MYSQL.resolve("V14__archive_tags.sql"));
        String postgresql = Files.readString(POSTGRESQL.resolve("V14__archive_tags.sql"));
        for (String column : List.of("id", "name", "enabled", "sort", "created_at", "updated_at")) {
            assertTrue(mysql.contains(column));
            assertTrue(postgresql.contains(column));
        }
        assertTrue(mysql.contains("UNIQUE KEY uk_archive_tag_name"));
        assertTrue(mysql.contains("chk_archive_tag_name_length"));
        assertTrue(postgresql.contains("CONSTRAINT uk_archive_tag_name UNIQUE"));
        assertTrue(postgresql.contains("char_length(btrim(name)) BETWEEN 1 AND 30"));
        assertTrue(postgresql.contains("SMALLINT"));
        assertTrue(postgresql.contains("BIGSERIAL"));
        assertTrue(mysql.contains("INSERT IGNORE INTO `archive_tag`"));
        assertTrue(postgresql.contains("ON CONFLICT (name) DO NOTHING"));
        for (String tag : List.of("剪纸", "刺绣", "木雕", "竹编", "瓷器", "皮影")) {
            assertTrue(mysql.contains("'" + tag + "'"));
            assertTrue(postgresql.contains("'" + tag + "'"));
        }
        String archiveService = Files.readString(Path.of("src/main/java/com/chengyi/service/ArchiveService.java"));
        assertFalse(archiveService.contains("FIND_IN_SET"));
        assertTrue(archiveService.contains("ArchiveTagService.applyExactCsvMatch"));
    }

    @Test
    void historicalDataUpgradeStepsArePreserved() throws IOException {
        Map<String, List<String>> requiredSteps = Map.of(
                "V3__archive_module.sql", List.of("INSERT INTO archive ", "INSERT INTO archive_step "),
                "V5__archive_cover_local.sql", List.of("/covers/jianzhi-baidie.jpg", "/covers/cixiu-ximei.jpg"),
                "V8__auth_interaction_hardening.sql", List.of("DELETE FROM like_record", "DELETE FROM favorite_record"),
                "V9__learning_full.sql", List.of("DELETE FROM learning_progress WHERE chapter_id IS NULL", "DROP CONSTRAINT uk_user_course"),
                "V10__ai_full.sql", List.of("UPDATE ai_task older", "ADD CONSTRAINT uk_ai_idempotency"),
                "V12__content_operations_full.sql", List.of("MASTER_ORIGINAL", "AI_INNOVATION", "LEARNER_PRACTICE")
        );
        for (Map.Entry<String, List<String>> entry : requiredSteps.entrySet()) {
            String sql = Files.readString(POSTGRESQL.resolve(entry.getKey()));
            for (String fragment : entry.getValue()) {
                assertTrue(sql.contains(fragment), entry.getKey() + " 缺少历史升级步骤: " + fragment);
            }
        }
        assertFalse(Pattern.compile("(?i)INSERT\\s+INTO\\s+\"user\"").matcher(readAll()).find(),
                "演示账号只能由 demo 初始化器创建");
    }

    @Test
    void scriptsAvoidMysqlSyntaxAndQuoteReservedUserTable() throws IOException {
        for (Path file : migrationFiles(POSTGRESQL)) {
            String sql = Files.readString(file).replaceAll("--[^\\r\\n]*", "");
            assertFalse(FORBIDDEN_DIALECT.matcher(sql).find(), file.getFileName() + " 含有 MySQL 方言");
            String withoutLiterals = sql.replaceAll("'(?:''|[^'])*'", "''");
            assertFalse(UNQUOTED_USER.matcher(withoutLiterals).find(),
                    file.getFileName() + " 中 user 表必须使用双引号");
        }
    }

    private static List<String> fileNames(Path directory) throws IOException {
        return migrationFiles(directory).stream().map(path -> path.getFileName().toString()).toList();
    }

    private static List<Path> migrationFiles(Path directory) throws IOException {
        try (var files = Files.list(directory)) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().matches("V\\d+__.+\\.sql"))
                    .sorted((left, right) -> Integer.compare(version(left), version(right)))
                    .toList();
        }
    }

    private static int version(Path path) {
        String fileName = path.getFileName().toString();
        return Integer.parseInt(fileName.substring(1, fileName.indexOf("__")));
    }

    private static String readAll() throws IOException {
        StringBuilder sql = new StringBuilder();
        for (Path file : migrationFiles(POSTGRESQL)) {
            sql.append(Files.readString(file)).append('\n');
        }
        return sql.toString();
    }
}
