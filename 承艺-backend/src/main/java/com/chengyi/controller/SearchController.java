package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.HotKeywordVO;
import com.chengyi.dto.SearchHistoryVO;
import com.chengyi.security.CurrentUser;
import com.chengyi.security.PublicApi;
import com.chengyi.security.UserContext;
import com.chengyi.service.SearchHistoryService;
import com.chengyi.service.SearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 全站聚合搜索、个人搜索历史与公开热门关键词。 */
@Tag(name = "搜索")
@RestController
@RequestMapping("/search")
public class SearchController {

    private final SearchService searchService;
    private final SearchHistoryService searchHistoryService;

    public SearchController(SearchService searchService, SearchHistoryService searchHistoryService) {
        this.searchService = searchService;
        this.searchHistoryService = searchHistoryService;
    }

    @PublicApi
    @Operation(summary = "聚合搜索：档案/课程/帖子/作品")
    @GetMapping("")
    public Result<SearchService.SearchResult> search(@RequestParam String keyword) {
        CurrentUser user = UserContext.get();
        return Result.ok(searchService.search(user == null ? null : user.id(), keyword));
    }

    @Operation(summary = "我的搜索历史")
    @GetMapping("/history")
    public Result<List<SearchHistoryVO>> history() {
        return Result.ok(searchHistoryService.history(UserContext.require().id()));
    }

    @Operation(summary = "删除一条我的搜索历史")
    @DeleteMapping("/history/{historyId}")
    public Result<Void> deleteHistory(@PathVariable Long historyId) {
        searchHistoryService.delete(UserContext.require().id(), historyId);
        return Result.ok();
    }

    @Operation(summary = "清空我的搜索历史")
    @DeleteMapping("/history")
    public Result<Void> clearHistory() {
        searchHistoryService.clear(UserContext.require().id());
        return Result.ok();
    }

    @PublicApi
    @Operation(summary = "公开热门搜索关键词")
    @GetMapping("/hot-keywords")
    public Result<List<HotKeywordVO>> hotKeywords(
            @RequestParam(defaultValue = "10") int limit) {
        return Result.ok(searchHistoryService.hotKeywords(limit));
    }
}
