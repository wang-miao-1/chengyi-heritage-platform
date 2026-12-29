package com.chengyi.security;

import com.chengyi.controller.LearningController;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LearningControllerSecurityTest {

    @Test
    void onlyCertificateVerificationIsPublicAmongNewEndpoints() throws NoSuchMethodException {
        assertFalse(LearningController.class.isAnnotationPresent(PublicApi.class));
        assertTrue(LearningController.class.getMethod("verifyCertificate", String.class)
                .isAnnotationPresent(PublicApi.class));

        Set<String> privateMethods = Set.of("checkIn", "checkInHistory", "checkInStats",
                "issueCertificate", "myCertificates");
        for (var method : LearningController.class.getDeclaredMethods()) {
            if (privateMethods.contains(method.getName())) {
                assertFalse(method.isAnnotationPresent(PublicApi.class), method.getName() + " 不应公开");
            }
        }
    }
}
