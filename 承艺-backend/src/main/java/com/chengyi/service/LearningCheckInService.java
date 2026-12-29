package com.chengyi.service;

import com.chengyi.dto.CheckInRequest;
import com.chengyi.dto.LearningCheckInStatsVO;
import com.chengyi.dto.LearningCheckInVO;

import java.util.List;

public interface LearningCheckInService {
    LearningCheckInVO checkIn(Long userId, CheckInRequest request);
    List<LearningCheckInVO> history(Long userId, Long courseId, Long chapterId);
    LearningCheckInStatsVO stats(Long userId, Long courseId);
}
