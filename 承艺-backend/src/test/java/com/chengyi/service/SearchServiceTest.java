package com.chengyi.service;

import com.chengyi.mapper.ArchiveMapper;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.MasterApplicationMapper;
import com.chengyi.mapper.PostMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.mapper.WorkMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SearchServiceTest {

    @Mock private ArchiveMapper archiveMapper;
    @Mock private CourseMapper courseMapper;
    @Mock private PostMapper postMapper;
    @Mock private WorkMapper workMapper;
    @Mock private UserMapper userMapper;
    @Mock private MasterApplicationMapper masterApplicationMapper;
    @Mock private SearchHistoryService searchHistoryService;

    private SearchService searchService;

    @BeforeEach
    void setUp() {
        searchService = new SearchService(archiveMapper, courseMapper, postMapper, workMapper,
                userMapper, masterApplicationMapper, searchHistoryService);
    }

    @Test
    void completedSearchRecordsTrimmedKeywordForCurrentUser() {
        searchService.search(9L, " 剪纸 ");

        verify(searchHistoryService).record(9L, "剪纸");
    }

    @Test
    void blankSearchDoesNotQueryOrRecord() {
        searchService.search(9L, "  ");

        verifyNoInteractions(archiveMapper, courseMapper, postMapper, workMapper,
                userMapper, masterApplicationMapper, searchHistoryService);
    }

    @Test
    void failedSearchDoesNotRecordHistoryOrHotEvent() {
        when(archiveMapper.selectList(any())).thenThrow(new IllegalStateException("query failed"));

        assertThrows(IllegalStateException.class, () -> searchService.search(9L, "剪纸"));

        verify(searchHistoryService, never()).record(any(), any());
    }
}
