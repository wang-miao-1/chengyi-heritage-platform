package com.chengyi.service;

import com.chengyi.dto.LearningPlanRequest;
import com.chengyi.dto.LearningPlanVO;

import java.util.List;

public interface LearningPlanService {
    List<LearningPlanVO> list(Long userId, String scope);
    LearningPlanVO create(Long userId, LearningPlanRequest request);
    LearningPlanVO get(Long userId, Long planId);
    LearningPlanVO update(Long userId, Long planId, LearningPlanRequest request);
    LearningPlanVO cancel(Long userId, Long planId);
}
