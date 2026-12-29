package com.chengyi.service;

import com.chengyi.mapper.AiTaskMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Update;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiTaskMapperSqlTest {

    @Test
    void quotaSqlUsesPortableStatementsWithoutMysqlDialect() throws Exception {
        String ensure = String.join(" ", AiTaskMapper.class
                .getMethod("ensureQuotaRow", Long.class, LocalDate.class)
                .getAnnotation(Insert.class).value()).toUpperCase(Locale.ROOT);
        String claim = String.join(" ", AiTaskMapper.class
                .getMethod("markQuotaSettled", Long.class, String.class)
                .getAnnotation(Update.class).value()).toUpperCase(Locale.ROOT);
        String settle = String.join(" ", AiTaskMapper.class
                .getMethod("settleQuota", Long.class, LocalDate.class, int.class)
                .getAnnotation(Update.class).value()).toUpperCase(Locale.ROOT);

        assertFalse(ensure.contains("INSERT IGNORE"));
        assertTrue(ensure.contains("WHERE NOT EXISTS"));
        assertFalse(claim.contains("JOIN"));
        assertTrue(claim.contains("QUOTA_STATE = 'RESERVED'"));
        assertFalse(settle.contains("JOIN"));
        assertFalse(settle.contains("AI_TASK"));
        assertTrue(settle.contains("CASE WHEN RESERVED_COUNT > 0"));
    }
}
