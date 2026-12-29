package com.chengyi.dto;

import java.time.LocalDateTime;

public record CourseCertificateVO(String certificateNo, Long courseId, String courseTitle,
                                  String learnerName, LocalDateTime issuedAt, boolean valid) {
}
