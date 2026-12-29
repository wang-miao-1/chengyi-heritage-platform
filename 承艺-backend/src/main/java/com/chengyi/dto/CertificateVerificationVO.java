package com.chengyi.dto;

import java.time.LocalDate;

public record CertificateVerificationVO(String certificateNo, String courseTitle, String learnerName,
                                        LocalDate issuedDate, boolean valid) {
}
