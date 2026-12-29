package com.chengyi.service;

import com.chengyi.dto.LearningPathDetailVO;
import com.chengyi.dto.LearningPathNodeRequest;
import com.chengyi.dto.LearningPathRequest;
import com.chengyi.dto.LearningPathSummaryVO;
import com.chengyi.security.CurrentUser;

import java.util.List;

public interface LearningPathService {
    List<LearningPathSummaryVO> list();
    LearningPathDetailVO detail(Long pathId, CurrentUser user);
    LearningPathSummaryVO createPath(LearningPathRequest request, CurrentUser user);
    LearningPathDetailVO addNode(Long pathId, LearningPathNodeRequest request, CurrentUser user);
    LearningPathDetailVO updateNode(Long pathId, Long nodeId, LearningPathNodeRequest request, CurrentUser user);
    void deleteNode(Long pathId, Long nodeId, CurrentUser user);
}
