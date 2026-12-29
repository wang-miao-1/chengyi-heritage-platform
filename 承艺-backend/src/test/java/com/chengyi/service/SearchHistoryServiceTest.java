package com.chengyi.service;

import com.chengyi.common.BizException;
import com.chengyi.entity.SearchEvent;
import com.chengyi.entity.SearchHistory;
import com.chengyi.mapper.SearchEventMapper;
import com.chengyi.mapper.SearchHistoryMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SearchHistoryServiceTest {

    @Mock private SearchHistoryMapper searchHistoryMapper;
    @Mock private SearchEventMapper searchEventMapper;

    private SearchHistoryService searchHistoryService;

    @BeforeEach
    void setUp() {
        searchHistoryService = new SearchHistoryService(searchHistoryMapper, searchEventMapper);
    }

    @Test
    void anonymousSearchOnlyCreatesAggregateEvent() {
        searchHistoryService.record(null, " 剪纸 ");

        ArgumentCaptor<SearchEvent> captor = ArgumentCaptor.forClass(SearchEvent.class);
        verify(searchEventMapper).insert(captor.capture());
        assertEquals("剪纸", captor.getValue().getKeyword());
        assertNull(captor.getValue().getUserId());
        verifyNoInteractions(searchHistoryMapper);
    }

    @Test
    void repeatedKeywordUpdatesExistingHistoryInsteadOfInserting() {
        SearchHistory existing = new SearchHistory();
        existing.setId(3L);
        existing.setUserId(9L);
        existing.setKeyword("刺绣");
        when(searchHistoryMapper.selectOne(any())).thenReturn(existing);

        searchHistoryService.record(9L, "刺绣");

        verify(searchHistoryMapper).update(isNull(), any());
        verify(searchHistoryMapper, never()).insert(any(SearchHistory.class));
        verify(searchEventMapper).insert(any(SearchEvent.class));
    }

    @Test
    void historyBeyondFiftyEntriesIsRemoved() {
        SearchHistory expired = new SearchHistory();
        expired.setId(51L);
        when(searchHistoryMapper.selectList(any())).thenReturn(List.of(expired));

        searchHistoryService.record(9L, "木雕");

        verify(searchHistoryMapper).delete(any());
    }

    @Test
    void deletingMissingOrForeignHistoryReturnsNotFound() {
        when(searchHistoryMapper.delete(any())).thenReturn(0);

        BizException error = assertThrows(BizException.class,
                () -> searchHistoryService.delete(9L, 3L));

        assertEquals(404, error.getCode());
    }
}
