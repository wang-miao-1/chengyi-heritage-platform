package com.chengyi.migration;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LearningPlanMigrationTest {
    private static final Path MYSQL = Path.of("src/main/resources/db/migration/V27__learning_plan_extension.sql");
    private static final Path POSTGRESQL = Path.of(
            "src/main/resources/db/migration/postgresql/V27__learning_plan_extension.sql");

    @Test
    void bothScriptsCreateOnlyLearningPlanWithConstraintsAndIndex() throws IOException {
        for (Path path : new Path[]{MYSQL, POSTGRESQL}) {
            String sql = Files.readString(path);
            assertEquals(1, countCreateTables(sql), path.toString());
            assertTrue(sql.contains("CREATE TABLE learning_plan"), path.toString());
            assertTrue(sql.contains("uk_learning_plan_user_course_week"), path.toString());
            assertTrue(sql.contains("idx_learning_plan_user_week"), path.toString());
            assertTrue(sql.contains("chk_learning_plan_targets"), path.toString());
            assertTrue(sql.contains("chk_learning_plan_week_monday"), path.toString());
            assertTrue(sql.contains("chk_learning_plan_status"), path.toString());
            assertTrue(sql.contains("chk_learning_plan_cancelled_at"), path.toString());
            assertFalse(sql.contains("completed_chapters"), path.toString());
            assertFalse(sql.contains("learning_minutes"), path.toString());
        }
    }

    @Test
    void eachDialectUsesItsNativeMondayCheck() throws IOException {
        assertTrue(Files.readString(MYSQL).contains("WEEKDAY(week_start) = 0"));
        assertTrue(Files.readString(POSTGRESQL).contains("EXTRACT(ISODOW FROM week_start) = 1"));
    }

    private int countCreateTables(String sql) {
        return (int) Pattern.compile("(?i)CREATE\\s+TABLE\\s+").matcher(sql).results().count();
    }
}
