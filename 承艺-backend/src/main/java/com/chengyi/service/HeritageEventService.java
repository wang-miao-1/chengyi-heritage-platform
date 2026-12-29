package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.dto.HeritageEventVO;
import com.chengyi.entity.HeritageEvent;
import com.chengyi.mapper.HeritageEventMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;

/**
 * 非遗文化日历服务
 */
@Service
public class HeritageEventService {

    private static final Set<String> CATEGORIES = Set.of("FESTIVAL", "CEREMONY", "EXHIBITION", "WORKSHOP");

    private final HeritageEventMapper eventMapper;

    public HeritageEventService(HeritageEventMapper eventMapper) {
        this.eventMapper = eventMapper;
    }

    /** 公开列表：指定年月的已发布事件 */
    public List<HeritageEventVO> listByMonth(int year, int month, String category) {
        YearMonth ym = YearMonth.of(year, month);
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();
        String cat = category == null || category.isBlank() ? null : category.trim().toUpperCase();
        if (cat != null && !CATEGORIES.contains(cat)) {
            throw new BizException(400, "分类无效");
        }
        return eventMapper.selectList(Wrappers.<HeritageEvent>lambdaQuery()
                        .eq(HeritageEvent::getStatus, "PUBLISHED")
                        .eq(cat != null, HeritageEvent::getCategory, cat)
                        .ge(HeritageEvent::getEventDate, start)
                        .le(HeritageEvent::getEventDate, end)
                        .orderByAsc(HeritageEvent::getEventDate))
                .stream().map(this::toVO).toList();
    }

    /** 即将到来的 N 个事件 */
    public List<HeritageEventVO> upcoming(int limit) {
        int size = Math.max(1, Math.min(limit, 50));
        return eventMapper.selectList(Wrappers.<HeritageEvent>lambdaQuery()
                        .eq(HeritageEvent::getStatus, "PUBLISHED")
                        .ge(HeritageEvent::getEventDate, LocalDate.now())
                        .orderByAsc(HeritageEvent::getEventDate)
                        .last("LIMIT " + size))
                .stream().map(this::toVO).toList();
    }

    public HeritageEventVO detail(Long id) {
        HeritageEvent event = eventMapper.selectById(id);
        if (event == null || !"PUBLISHED".equals(event.getStatus())) {
            throw new BizException(404, "事件不存在");
        }
        return toVO(event);
    }

    /** 管理员创建事件 */
    @Transactional
    public HeritageEventVO create(HeritageEvent event) {
        validate(event);
        event.setStatus(event.getStatus() == null ? "PUBLISHED" : event.getStatus());
        event.setCreatedAt(java.time.LocalDateTime.now());
        event.setUpdatedAt(java.time.LocalDateTime.now());
        eventMapper.insert(event);
        return toVO(event);
    }

    @Transactional
    public HeritageEventVO update(Long id, HeritageEvent event) {
        HeritageEvent existing = eventMapper.selectById(id);
        if (existing == null) {
            throw new BizException(404, "事件不存在");
        }
        validate(event);
        event.setId(id);
        event.setUpdatedAt(java.time.LocalDateTime.now());
        eventMapper.updateById(event);
        return toVO(eventMapper.selectById(id));
    }

    @Transactional
    public void delete(Long id) {
        eventMapper.deleteById(id);
    }

    private void validate(HeritageEvent event) {
        if (event.getTitle() == null || event.getTitle().trim().isEmpty() || event.getTitle().length() > 100) {
            throw new BizException(400, "标题须为 1~100 字");
        }
        if (event.getEventDate() == null) {
            throw new BizException(400, "请指定日期");
        }
        String cat = event.getCategory() == null ? "FESTIVAL" : event.getCategory().trim().toUpperCase();
        if (!CATEGORIES.contains(cat)) {
            throw new BizException(400, "分类无效");
        }
        event.setCategory(cat);
    }

    private HeritageEventVO toVO(HeritageEvent e) {
        return new HeritageEventVO(e.getId(), e.getTitle(), e.getEventDate(), e.getDescription(),
                e.getCategory(), e.getCoverUrl(), e.getLocation(), e.getCreatedAt());
    }
}
