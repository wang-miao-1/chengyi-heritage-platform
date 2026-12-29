package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.dto.DailyKnowledgeVO;
import com.chengyi.entity.DailyKnowledge;
import com.chengyi.mapper.DailyKnowledgeMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

/**
 * 每日非遗知识服务
 */
@Service
public class DailyKnowledgeService {

    private final DailyKnowledgeMapper knowledgeMapper;

    public DailyKnowledgeService(DailyKnowledgeMapper knowledgeMapper) {
        this.knowledgeMapper = knowledgeMapper;
    }

    /** 今日知识：优先取当天发布，其次取最近一条 */
    public DailyKnowledgeVO today() {
        LocalDate today = LocalDate.now();
        List<DailyKnowledge> list = knowledgeMapper.selectList(Wrappers.<DailyKnowledge>lambdaQuery()
                .eq(DailyKnowledge::getStatus, "PUBLISHED")
                .le(DailyKnowledge::getPublishDate, today)
                .orderByDesc(DailyKnowledge::getPublishDate)
                .orderByDesc(DailyKnowledge::getId)
                .last("LIMIT 1"));
        return list.isEmpty() ? null : toVO(list.get(0));
    }

    public List<DailyKnowledgeVO> list(int limit) {
        int size = Math.max(1, Math.min(limit, 50));
        return knowledgeMapper.selectList(Wrappers.<DailyKnowledge>lambdaQuery()
                        .eq(DailyKnowledge::getStatus, "PUBLISHED")
                        .le(DailyKnowledge::getPublishDate, LocalDate.now())
                        .orderByDesc(DailyKnowledge::getPublishDate)
                        .orderByDesc(DailyKnowledge::getId)
                        .last("LIMIT " + size))
                .stream().map(this::toVO).toList();
    }

    private DailyKnowledgeVO toVO(DailyKnowledge k) {
        return new DailyKnowledgeVO(k.getId(), k.getTitle(), k.getContent(),
                k.getCategory(), k.getPublishDate());
    }
}
