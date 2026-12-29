package com.chengyi.migration;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContentAppealMigrationTest {

    private static final Path MYSQL = Path.of("src/main/resources/db/migration/V26__content_appeal_extension.sql");
    private static final Path POSTGRESQL = Path.of(
            "src/main/resources/db/migration/postgresql/V26__content_appeal_extension.sql");

    @Test
    void bothScriptsCreateOnlyAppealTableWithConcurrencyGuards() throws IOException {
        for (Path path : new Path[]{MYSQL, POSTGRESQL}) {
            String sql = Files.readString(path);
            assertEquals(1, countCreateTables(sql), path.toString());
            assertTrue(sql.contains("CREATE TABLE content_appeal"), path.toString());
            assertTrue(sql.contains("uk_content_appeal_pending"), path.toString());
            assertTrue(sql.contains("pending_appellant_id"), path.toString());
            assertTrue(sql.contains("chk_content_appeal_pending_guard"), path.toString());
            assertTrue(sql.contains("chk_content_appeal_handled_fields"), path.toString());
            assertTrue(sql.contains("idx_content_appeal_appellant_created"), path.toString());
            assertTrue(sql.contains("idx_content_appeal_status_created"), path.toString());
            assertTrue(sql.contains("idx_content_appeal_target"), path.toString());
        }
    }

    @Test
    void bothScriptsAllowAppealNotificationsUsingNativeConstraintSyntax() throws IOException {
        String mysql = Files.readString(MYSQL);
        String postgresql = Files.readString(POSTGRESQL);
        assertTrue(mysql.contains("ALTER TABLE notification DROP CHECK chk_notification_type"));
        assertTrue(postgresql.contains("ALTER TABLE notification DROP CONSTRAINT chk_notification_type"));
        assertTrue(mysql.contains("'REPORT', 'APPEAL'"));
        assertTrue(postgresql.contains("'REPORT', 'APPEAL'"));
    }

    private int countCreateTables(String sql) {
        return (int) Pattern.compile("(?i)CREATE\\s+TABLE\\s+").matcher(sql).results().count();
    }
}
