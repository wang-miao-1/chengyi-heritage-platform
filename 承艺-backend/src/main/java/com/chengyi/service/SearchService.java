package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.dto.MasterSearchVO;
import com.chengyi.entity.Archive;
import com.chengyi.entity.Course;
import com.chengyi.entity.MasterApplication;
import com.chengyi.entity.Post;
import com.chengyi.entity.User;
import com.chengyi.entity.Work;
import com.chengyi.mapper.ArchiveMapper;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.MasterApplicationMapper;
import com.chengyi.mapper.PostMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.mapper.WorkMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 全站聚合搜索，只返回与公开页面一致的可见内容。 */
@Service
public class SearchService {

    private static final int LIMIT = 10;
    private static final String STATUS_ACTIVE = "ACTIVE";

    private final ArchiveMapper archiveMapper;
    private final CourseMapper courseMapper;
    private final PostMapper postMapper;
    private final WorkMapper workMapper;
    private final UserMapper userMapper;
    private final MasterApplicationMapper masterApplicationMapper;
    private final SearchHistoryService searchHistoryService;

    public SearchService(ArchiveMapper archiveMapper, CourseMapper courseMapper,
                         PostMapper postMapper, WorkMapper workMapper,
                         UserMapper userMapper, MasterApplicationMapper masterApplicationMapper,
                         SearchHistoryService searchHistoryService) {
        this.archiveMapper = archiveMapper;
        this.courseMapper = courseMapper;
        this.postMapper = postMapper;
        this.workMapper = workMapper;
        this.userMapper = userMapper;
        this.masterApplicationMapper = masterApplicationMapper;
        this.searchHistoryService = searchHistoryService;
    }

    /** 各模块按公开状态过滤后进行 LIKE 查询，每类最多 10 条。 */
    public SearchResult search(String keyword) {
        return search(null, keyword);
    }

    /** 聚合查询成功后才记录搜索事件，空白关键词不产生历史或热门事件。 */
    public SearchResult search(Long userId, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return new SearchResult(List.of(), List.of(), List.of(), List.of(), List.of());
        }
        String like = keyword.trim();
        if (like.length() > 100) {
            throw new com.chengyi.common.BizException(400, "搜索关键词最多 100 字符");
        }

        List<Archive> archives = archiveMapper.selectList(Wrappers.<Archive>lambdaQuery()
                .eq(Archive::getStatus, "PUBLISHED")
                .and(w -> w.like(Archive::getName, like)
                        .or().like(Archive::getIntro, like)
                        .or().like(Archive::getHistory, like))
                .last("limit " + LIMIT));

        List<Course> courses = courseMapper.selectList(Wrappers.<Course>lambdaQuery()
                .eq(Course::getStatus, "PUBLISHED")
                .and(w -> w.like(Course::getTitle, like)
                        .or().like(Course::getIntro, like))
                .last("limit " + LIMIT));

        List<Post> posts = postMapper.selectList(Wrappers.<Post>lambdaQuery()
                .eq(Post::getStatus, PostService.STATUS_PUBLISHED)
                .like(Post::getContent, like)
                .last("limit " + LIMIT));

        List<Work> works = workMapper.selectList(Wrappers.<Work>lambdaQuery()
                .eq(Work::getStatus, WorkService.STATUS_APPROVED)
                .like(Work::getTitle, like)
                .last("limit " + LIMIT));

        SearchResult result = new SearchResult(archives, courses, posts, works, searchMasters(like));
        searchHistoryService.record(userId, like);
        return result;
    }

    /** 搜索审核通过的入驻资料，并补齐当前有效用户的公开昵称与头像。 */
    private List<MasterSearchVO> searchMasters(String keyword) {
        List<MasterApplication> directMatches = masterApplicationMapper.selectList(
                Wrappers.<MasterApplication>lambdaQuery()
                        .eq(MasterApplication::getStatus, MasterApplicationService.STATUS_APPROVED)
                        .and(w -> w.like(MasterApplication::getRealName, keyword)
                                .or().like(MasterApplication::getCraftType, keyword)
                                .or().like(MasterApplication::getBio, keyword))
                        .orderByDesc(MasterApplication::getId)
                        .last("limit " + LIMIT));

        Map<Long, MasterApplication> applicationsByUser = new LinkedHashMap<>();
        for (MasterApplication application : directMatches) {
            applicationsByUser.putIfAbsent(application.getUserId(), application);
        }

        // 同时支持按当前用户昵称检索，但仍要求存在审核通过的入驻申请。
        List<User> nicknameMatches = userMapper.selectList(Wrappers.<User>lambdaQuery()
                .eq(User::getStatus, STATUS_ACTIVE)
                .eq(User::getRole, "MASTER")
                .like(User::getNickname, keyword)
                .last("limit " + LIMIT));
        if (!nicknameMatches.isEmpty()) {
            List<Long> userIds = nicknameMatches.stream().map(User::getId).toList();
            List<MasterApplication> nicknameApplications = masterApplicationMapper.selectList(
                    Wrappers.<MasterApplication>lambdaQuery()
                            .eq(MasterApplication::getStatus, MasterApplicationService.STATUS_APPROVED)
                            .in(MasterApplication::getUserId, userIds)
                            .orderByDesc(MasterApplication::getId));
            for (MasterApplication application : nicknameApplications) {
                applicationsByUser.putIfAbsent(application.getUserId(), application);
            }
        }

        if (applicationsByUser.isEmpty()) {
            return List.of();
        }
        Map<Long, User> users = userMapper.selectBatchIds(applicationsByUser.keySet()).stream()
                .filter(user -> STATUS_ACTIVE.equals(user.getStatus()))
                .collect(Collectors.toMap(User::getId, Function.identity()));

        List<MasterSearchVO> result = new ArrayList<>();
        for (MasterApplication application : applicationsByUser.values()) {
            User user = users.get(application.getUserId());
            if (user == null) {
                continue;
            }
            result.add(new MasterSearchVO(user.getId(), user.getNickname(), user.getAvatarUrl(),
                    application.getRealName(), application.getCraftType(), application.getBio()));
            if (result.size() == LIMIT) {
                break;
            }
        }
        return result;
    }

    /** 聚合搜索结果。 */
    public record SearchResult(List<Archive> archives, List<Course> courses,
                               List<Post> posts, List<Work> works,
                               List<MasterSearchVO> masters) {
    }
}
