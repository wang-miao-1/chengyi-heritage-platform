package com.chengyi.migration;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PublicCurationMigrationStaticTest {
    private static final Path MYSQL = Path.of(
            "src/main/resources/db/migration/V28__public_curation_extension.sql");
    private static final Path POSTGRESQL = Path.of(
            "src/main/resources/db/migration/postgresql/V28__public_curation_extension.sql");

    @Test
    void bothDialectsCreateOnlyTheTwoCurationTables() throws IOException {
        for (Path path : List.of(MYSQL, POSTGRESQL)) {
            String sql = Files.readString(path);
            Set<String> tables = Pattern.compile("(?i)CREATE\\s+TABLE\\s+([a-z_][a-z0-9_]*)")
                    .matcher(sql).results().map(result -> result.group(1).toLowerCase())
                    .collect(Collectors.toSet());
            assertEquals(Set.of("curated_collection", "curated_collection_item"), tables);
            assertFalse(sql.toUpperCase().contains("ALTER TABLE"));
            for (String fragment : List.of("uk_curated_collection_item_work",
                    "uk_curated_collection_item_sort", "chk_curated_collection_status",
                    "chk_curated_collection_item_sort", "idx_curated_collection_public",
                    "idx_curated_collection_owner", "ON DELETE CASCADE", "CHECK")) {
                assertTrue(sql.contains(fragment), path + " 缺少 " + fragment);
            }
        }
    }

    @Test
    void dialectSpecificIdentityAndTimestampDefinitionsArePresent() throws IOException {
        String mysql = Files.readString(MYSQL);
        String postgresql = Files.readString(POSTGRESQL);
        assertTrue(mysql.contains("BIGINT AUTO_INCREMENT PRIMARY KEY"));
        assertTrue(mysql.contains("ON UPDATE CURRENT_TIMESTAMP"));
        assertTrue(mysql.contains("CHAR_LENGTH(TRIM(title))"));
        assertTrue(postgresql.contains("id BIGSERIAL PRIMARY KEY"));
        assertTrue(postgresql.contains("EXECUTE FUNCTION cy_set_updated_at()"));
        assertTrue(postgresql.contains("char_length(btrim(title))"));
        assertFalse(postgresql.contains("AUTO_INCREMENT"));
        assertFalse(postgresql.contains("ON UPDATE CURRENT_TIMESTAMP"));
    }
}
