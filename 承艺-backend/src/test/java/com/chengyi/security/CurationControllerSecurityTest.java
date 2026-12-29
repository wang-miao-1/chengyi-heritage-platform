package com.chengyi.security;

import com.chengyi.controller.CurationController;
import com.chengyi.controller.PublicCurationController;
import com.chengyi.dto.PublicCurationDetailVO;
import com.chengyi.dto.PublicCurationItemVO;
import com.chengyi.dto.PublicCurationSummaryVO;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CurationControllerSecurityTest {

    @Test
    void onlyPublicControllerIsExemptFromLogin() {
        assertFalse(CurationController.class.isAnnotationPresent(PublicApi.class));
        for (var method : CurationController.class.getDeclaredMethods()) {
            assertFalse(method.isAnnotationPresent(PublicApi.class), method.getName() + " 不应公开");
        }
        assertTrue(PublicCurationController.class.isAnnotationPresent(PublicApi.class));
    }

    @Test
    void publicDtosExposeOnlyCurationDisplayFields() {
        assertEquals(Set.of("id", "title", "description", "coverUrl", "ownerNickname",
                "itemCount", "publishedAt"), fields(PublicCurationSummaryVO.class));
        assertEquals(Set.of("id", "title", "description", "coverUrl", "ownerNickname",
                "itemCount", "publishedAt", "items"), fields(PublicCurationDetailVO.class));
        assertEquals(Set.of("id", "title", "imageUrl", "ownerId", "ownerNickname", "note"),
                fields(PublicCurationItemVO.class));
    }

    private Set<String> fields(Class<?> type) {
        return Arrays.stream(type.getRecordComponents()).map(RecordComponent::getName)
                .collect(Collectors.toSet());
    }
}
