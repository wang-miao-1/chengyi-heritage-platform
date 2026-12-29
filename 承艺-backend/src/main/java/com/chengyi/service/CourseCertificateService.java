package com.chengyi.service;

import com.chengyi.dto.CertificateVerificationVO;
import com.chengyi.dto.CourseCertificateVO;

import java.util.List;

public interface CourseCertificateService {
    CourseCertificateVO issue(Long userId, Long courseId);
    List<CourseCertificateVO> myCertificates(Long userId);
    CertificateVerificationVO verify(String certificateNo);
}
