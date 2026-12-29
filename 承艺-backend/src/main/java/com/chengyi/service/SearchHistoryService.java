package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.dto.HotKeywordVO;
import com.chengyi.dto.SearchHistoryVO;
import com.chengyi.entity.SearchEvent;
import com.chengyi.entity.SearchHistory;
import com.chengyi.mapper.SearchEventMapper;
import com.chengyi.mapper.SearchHistoryMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class SearchHistoryService {

    static final int MAX_HISTORY_SIZE = 50;
    private static final int MAX_HOT_KEYWORDS = 20;

    private final SearchHistoryMapper searchHistoryMapper;
    private final SearchEventMapper searchEventMapper;

    public SearchHistoryService(SearchHistoryMapper searchHistoryMapper,
                                SearchEventMapper searchEventMapper) {
        this.searchHistoryMapper = searchHistoryMapper;
        this.searchEventMapper = searchEventMapper;
    }

    /** 搜索完成后记录原始事件；登录用户另维护去重的最近搜索列表。 */
    public void record(Long userId, String keyword) {
        String value = normalizeKeyword(keyword);
        if (value == null) {
            return;
        }

        SearchEvent event = new SearchEvent();
        event.setUserId(userId);
        event.setKeyword(value);
        searchEventMapper.insert(event);
        if (userId == null) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        SearchHistory existing = searchHistoryMapper.selectOne(Wrappers.<SearchHistory>lambdaQuery()
                .eq(SearchHistory::getUserId, userId)
                .eq(SearchHistory::getKeyword, value)
                .last("LIMIT 1"));
        if (existing != null) {
            searchHistoryMapper.update(null, Wrappers.<SearchHistory>update()
                    .eq("id", existing.getId())
                    .eq("user_id", userId)
                    .set("last_searched_at", now));
        } else {
            SearchHistory history = new SearchHistory();
            history.setUserId(userId);
            history.setKeyword(value);
            history.setLastSearchedAt(now);
            try {
                searchHistoryMapper.insert(history);
            } catch (DuplicateKeyException ignored) {
                // 并发搜索已由另一请求建立同一关键词，保留其历史记录即可。
            }
        }
        trimHistory(userId);
    }

    public List<SearchHistoryVO> history(Long userId) {
        return searchHistoryMapper.selectList(Wrappers.<SearchHistory>lambdaQuery()
                        .eq(SearchHistory::getUserId, userId)
                        .orderByDesc(SearchHistory::getLastSearchedAt)
                        .orderByDesc(SearchHistory::getId)
                        .last("LIMIT " + MAX_HISTORY_SIZE))
                .stream()
                .map(item -> new SearchHistoryVO(item.getId(), item.getKeyword(), item.getLastSearchedAt()))
                .toList();
    }

    public void delete(Long userId, Long historyId) {
        if (historyId == null || historyId <= 0) {
            throw new BizException(400, "搜索历史 id 必须为正数");
        }
        int deleted = searchHistoryMapper.delete(Wrappers.<SearchHistory>lambdaQuery()
                .eq(SearchHistory::getId, historyId)
                .eq(SearchHistory::getUserId, userId));
        if (deleted == 0) {
            throw new BizException(404, "搜索历史不存在");
        }
    }

    public void clear(Long userId) {
        searchHistoryMapper.delete(Wrappers.<SearchHistory>lambdaQuery()
                .eq(SearchHistory::getUserId, userId));
    }

    /** 仅返回关键词及事件次数，不查询或暴露任何用户字段。 */
    public List<HotKeywordVO> hotKeywords(int limit) {
        if (limit < 1 || limit > MAX_HOT_KEYWORDS) {
            throw new BizException(400, "热门关键词数量须为 1～20");
        }
        return searchEventMapper.findHotKeywords(limit);
    }

    private void trimHistory(Long userId) {
        List<SearchHistory> expired = searchHistoryMapper.selectList(Wrappers.<SearchHistory>query()
                .select("id")
                .eq("user_id", userId)
                .orderByDesc("last_searched_at", "id")
                .last("LIMIT 1000 OFFSET " + MAX_HISTORY_SIZE));
        if (!expired.isEmpty()) {
            searchHistoryMapper.delete(Wrappers.<SearchHistory>query()
                    .eq("user_id", userId)
                    .in("id", expired.stream().map(SearchHistory::getId).toList()));
        }
    }

    private String normalizeKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String value = keyword.trim();
        if (value.length() > 100) {
            throw new BizException(400, "搜索关键词最多 100 字符");
        }
        return value;
    }
}
