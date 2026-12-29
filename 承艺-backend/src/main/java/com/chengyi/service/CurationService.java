package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chengyi.common.BizException;
import com.chengyi.dto.CurationItemVO;
import com.chengyi.dto.CuratedCollectionItemRequest;
import com.chengyi.dto.CuratedCollectionItemsRequest;
import com.chengyi.dto.CuratedCollectionRequest;
import com.chengyi.dto.CuratedCollectionVO;
import com.chengyi.dto.PageResult;
import com.chengyi.dto.PublicCurationDetailVO;
import com.chengyi.dto.PublicCurationItemVO;
import com.chengyi.dto.PublicCurationSummaryVO;
import com.chengyi.entity.CuratedCollection;
import com.chengyi.entity.CuratedCollectionItem;
import com.chengyi.entity.User;
import com.chengyi.entity.Work;
import com.chengyi.mapper.CuratedCollectionItemMapper;
import com.chengyi.mapper.CuratedCollectionMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.mapper.WorkMapper;
import com.chengyi.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CurationService {
    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_PUBLISHED = "PUBLISHED";
    private static final Set<String> STATUSES = Set.of(STATUS_DRAFT, STATUS_PUBLISHED);
    private static final int MAX_ITEMS = 50;

    private final CuratedCollectionMapper collectionMapper;
    private final CuratedCollectionItemMapper itemMapper;
    private final WorkMapper workMapper;
    private final UserMapper userMapper;

    public CurationService(CuratedCollectionMapper collectionMapper,
                           CuratedCollectionItemMapper itemMapper,
                           WorkMapper workMapper,
                           UserMapper userMapper) {
        this.collectionMapper = collectionMapper;
        this.itemMapper = itemMapper;
        this.workMapper = workMapper;
        this.userMapper = userMapper;
    }

    @Transactional
    public CuratedCollectionVO create(CurrentUser user, CuratedCollectionRequest request) {
        requireAuthenticated(user);
        String status = normalizeStatus(request.status(), STATUS_DRAFT);
        List<CuratedCollectionItemRequest> items = request.items() == null
                ? List.of() : normalizeItems(request.items());
        if (STATUS_PUBLISHED.equals(status)) {
            validatePublishSize(items.size());
        }
        requireApprovedWorks(items);

        CuratedCollection collection = new CuratedCollection();
        collection.setOwnerId(user.id());
        applyMetadata(collection, request);
        collection.setStatus(status);
        LocalDateTime now = LocalDateTime.now();
        collection.setPublishedAt(STATUS_PUBLISHED.equals(status) ? now : null);
        collection.setCreatedAt(now);
        collection.setUpdatedAt(now);
        collectionMapper.insert(collection);
        insertItems(collection.getId(), items, now);
        return toPrivateList(List.of(collection)).get(0);
    }

    public PageResult<CuratedCollectionVO> mine(CurrentUser user, int page, int size) {
        requireAuthenticated(user);
        Page<CuratedCollection> result = collectionMapper.selectPage(
                new Page<>(Math.max(page, 1), clampSize(size)),
                Wrappers.<CuratedCollection>lambdaQuery()
                        .eq(CuratedCollection::getOwnerId, user.id())
                        .orderByDesc(CuratedCollection::getUpdatedAt)
                        .orderByDesc(CuratedCollection::getId));
        return new PageResult<>(toPrivateList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    public CuratedCollectionVO detail(Long id, CurrentUser user) {
        CuratedCollection collection = required(id);
        requireOwnerOrAdmin(collection, user);
        return toPrivateList(List.of(collection)).get(0);
    }

    @Transactional
    public CuratedCollectionVO update(Long id, CurrentUser user, CuratedCollectionRequest request) {
        CuratedCollection collection = required(id);
        requireOwnerOrAdmin(collection, user);
        String targetStatus = normalizeStatus(request.status(), collection.getStatus());
        List<CuratedCollectionItemRequest> requestedItems = request.items() == null
                ? null : normalizeItems(request.items());
        if (STATUS_PUBLISHED.equals(targetStatus)) {
            if (requestedItems == null) {
                validatePublishableItems(sortedItems(id));
            } else {
                validatePublishSize(requestedItems.size());
                requireApprovedWorks(requestedItems);
            }
        } else if (requestedItems != null) {
            requireApprovedWorks(requestedItems);
        }

        applyMetadata(collection, request);
        LocalDateTime now = LocalDateTime.now();
        if (STATUS_PUBLISHED.equals(targetStatus)) {
            if (!STATUS_PUBLISHED.equals(collection.getStatus()) || collection.getPublishedAt() == null) {
                collection.setPublishedAt(now);
            }
        } else {
            collection.setPublishedAt(null);
        }
        collection.setStatus(targetStatus);
        collection.setUpdatedAt(now);
        if (requestedItems != null) {
            replaceStoredItems(id, requestedItems, now);
        }
        collectionMapper.updateById(collection);
        return toPrivateList(List.of(collection)).get(0);
    }

    @Transactional
    public CuratedCollectionVO replaceItems(Long id, CurrentUser user,
                                            CuratedCollectionItemsRequest request) {
        CuratedCollection collection = required(id);
        requireOwnerOrAdmin(collection, user);
        List<CuratedCollectionItemRequest> items = normalizeItems(request.items());
        if (STATUS_PUBLISHED.equals(collection.getStatus())) {
            validatePublishSize(items.size());
        }
        requireApprovedWorks(items);
        LocalDateTime now = LocalDateTime.now();
        replaceStoredItems(id, items, now);
        collection.setUpdatedAt(now);
        collectionMapper.updateById(collection);
        return toPrivateList(List.of(collection)).get(0);
    }

    @Transactional
    public CuratedCollectionVO publish(Long id, CurrentUser user) {
        CuratedCollection collection = required(id);
        requireOwnerOrAdmin(collection, user);
        validatePublishableItems(sortedItems(id));
        LocalDateTime now = LocalDateTime.now();
        if (!STATUS_PUBLISHED.equals(collection.getStatus()) || collection.getPublishedAt() == null) {
            collection.setPublishedAt(now);
        }
        collection.setStatus(STATUS_PUBLISHED);
        collection.setUpdatedAt(now);
        collectionMapper.updateById(collection);
        return toPrivateList(List.of(collection)).get(0);
    }

    @Transactional
    public CuratedCollectionVO unpublish(Long id, CurrentUser user) {
        CuratedCollection collection = required(id);
        requireOwnerOrAdmin(collection, user);
        collection.setStatus(STATUS_DRAFT);
        collection.setPublishedAt(null);
        collection.setUpdatedAt(LocalDateTime.now());
        collectionMapper.updateById(collection);
        return toPrivateList(List.of(collection)).get(0);
    }

    @Transactional
    public void delete(Long id, CurrentUser user) {
        CuratedCollection collection = required(id);
        requireOwnerOrAdmin(collection, user);
        itemMapper.delete(Wrappers.<CuratedCollectionItem>lambdaQuery()
                .eq(CuratedCollectionItem::getCollectionId, id));
        collectionMapper.deleteById(id);
    }

    public PageResult<PublicCurationSummaryVO> publicPage(int page, int size) {
        Page<CuratedCollection> result = collectionMapper.selectPage(
                new Page<>(Math.max(page, 1), clampSize(size)),
                Wrappers.<CuratedCollection>lambdaQuery()
                        .eq(CuratedCollection::getStatus, STATUS_PUBLISHED)
                        .orderByDesc(CuratedCollection::getPublishedAt)
                        .orderByDesc(CuratedCollection::getId));
        CurationData data = loadData(result.getRecords());
        List<PublicCurationSummaryVO> records = result.getRecords().stream()
                .map(collection -> {
                    long visibleCount = visibleItems(collection.getId(), data).size();
                    return new PublicCurationSummaryVO(collection.getId(), collection.getTitle(),
                            collection.getDescription(), collection.getCoverUrl(),
                            nickname(data, collection.getOwnerId()), visibleCount, collection.getPublishedAt());
                }).toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    public PublicCurationDetailVO publicDetail(Long id) {
        CuratedCollection collection = collectionMapper.selectById(id);
        if (collection == null || !STATUS_PUBLISHED.equals(collection.getStatus())) {
            throw new BizException(404, "策展不存在或尚未公开");
        }
        CurationData data = loadData(List.of(collection));
        List<PublicCurationItemVO> items = visibleItems(id, data).stream()
                .map(view -> {
                    Work work = view.work();
                    return new PublicCurationItemVO(work.getId(), work.getTitle(), work.getImageUrl(),
                            work.getUserId(), view.ownerNickname(), view.item().getNote());
                }).toList();
        return new PublicCurationDetailVO(collection.getId(), collection.getTitle(),
                collection.getDescription(), collection.getCoverUrl(),
                nickname(data, collection.getOwnerId()), items.size(), collection.getPublishedAt(), items);
    }

    private void applyMetadata(CuratedCollection collection, CuratedCollectionRequest request) {
        collection.setTitle(normalizeTitle(request.title()));
        collection.setDescription(normalizeOptional(request.description(), 2000, "策展描述"));
        collection.setCoverUrl(normalizeCoverUrl(request.coverUrl()));
    }

    private List<CuratedCollectionItemRequest> normalizeItems(List<CuratedCollectionItemRequest> requests) {
        if (requests == null) {
            throw new BizException("作品列表不能为空");
        }
        if (requests.size() > MAX_ITEMS) {
            throw new BizException("每个策展最多收录 50 件作品");
        }
        Set<Long> workIds = new HashSet<>();
        List<CuratedCollectionItemRequest> normalized = new ArrayList<>(requests.size());
        for (CuratedCollectionItemRequest request : requests) {
            if (request == null || request.workId() == null || request.workId() <= 0) {
                throw new BizException("作品编号不合法");
            }
            if (!workIds.add(request.workId())) {
                throw new BizException("同一策展不能重复添加作品");
            }
            normalized.add(new CuratedCollectionItemRequest(request.workId(),
                    normalizeOptional(request.note(), 500, "单品备注")));
        }
        return normalized;
    }

    private void requireApprovedWorks(List<CuratedCollectionItemRequest> items) {
        if (items.isEmpty()) return;
        Set<Long> workIds = items.stream().map(CuratedCollectionItemRequest::workId).collect(Collectors.toSet());
        Map<Long, Work> works = workMapper.selectBatchIds(workIds).stream()
                .collect(Collectors.toMap(Work::getId, Function.identity()));
        for (CuratedCollectionItemRequest item : items) {
            Work work = works.get(item.workId());
            if (work == null) {
                throw new BizException(404, "作品不存在");
            }
            if (!WorkService.STATUS_APPROVED.equals(work.getStatus())) {
                throw new BizException(409, "只能收录审核通过的作品");
            }
        }
    }

    private void validatePublishableItems(List<CuratedCollectionItem> storedItems) {
        validatePublishSize(storedItems.size());
        requireApprovedWorks(storedItems.stream()
                .map(item -> new CuratedCollectionItemRequest(item.getWorkId(), item.getNote()))
                .toList());
    }

    private void validatePublishSize(int count) {
        if (count < 1) {
            throw new BizException(409, "发布策展至少需要 1 件作品");
        }
        if (count > MAX_ITEMS) {
            throw new BizException(409, "每个策展最多发布 50 件作品");
        }
    }

    private List<CuratedCollectionItem> sortedItems(Long collectionId) {
        return itemMapper.selectList(Wrappers.<CuratedCollectionItem>lambdaQuery()
                .eq(CuratedCollectionItem::getCollectionId, collectionId)
                .orderByAsc(CuratedCollectionItem::getSortOrder)
                .orderByAsc(CuratedCollectionItem::getId));
    }

    private void replaceStoredItems(Long collectionId, List<CuratedCollectionItemRequest> items,
                                    LocalDateTime now) {
        itemMapper.delete(Wrappers.<CuratedCollectionItem>lambdaQuery()
                .eq(CuratedCollectionItem::getCollectionId, collectionId));
        insertItems(collectionId, items, now);
    }

    private void insertItems(Long collectionId, List<CuratedCollectionItemRequest> items,
                             LocalDateTime now) {
        for (int index = 0; index < items.size(); index++) {
            CuratedCollectionItemRequest request = items.get(index);
            CuratedCollectionItem item = new CuratedCollectionItem();
            item.setCollectionId(collectionId);
            item.setWorkId(request.workId());
            item.setNote(request.note());
            item.setSortOrder(index);
            item.setCreatedAt(now);
            itemMapper.insert(item);
        }
    }

    private List<CuratedCollectionVO> toPrivateList(List<CuratedCollection> collections) {
        if (collections.isEmpty()) return List.of();
        CurationData data = loadData(collections);
        return collections.stream().map(collection -> {
            List<CurationItemVO> items = data.items().getOrDefault(collection.getId(), List.of()).stream()
                    .map(view -> {
                        Work work = view.work();
                        return new CurationItemVO(view.item().getWorkId(),
                                work == null ? null : work.getTitle(),
                                work == null ? null : work.getImageUrl(),
                                work == null ? null : work.getUserId(),
                                view.ownerNickname(), view.item().getNote(), view.item().getSortOrder(),
                                work == null ? null : work.getStatus());
                    }).toList();
            return new CuratedCollectionVO(collection.getId(), collection.getOwnerId(), collection.getTitle(),
                    collection.getDescription(), collection.getCoverUrl(),
                    nickname(data, collection.getOwnerId()), collection.getStatus(), items.size(),
                    collection.getPublishedAt(), collection.getCreatedAt(), collection.getUpdatedAt(), items);
        }).toList();
    }

    private CurationData loadData(List<CuratedCollection> collections) {
        if (collections.isEmpty()) return new CurationData(Map.of(), Map.of());
        List<Long> collectionIds = collections.stream().map(CuratedCollection::getId).toList();
        List<CuratedCollectionItem> items = itemMapper.selectList(Wrappers.<CuratedCollectionItem>lambdaQuery()
                .in(CuratedCollectionItem::getCollectionId, collectionIds)
                .orderByAsc(CuratedCollectionItem::getCollectionId)
                .orderByAsc(CuratedCollectionItem::getSortOrder)
                .orderByAsc(CuratedCollectionItem::getId));
        Set<Long> workIds = items.stream().map(CuratedCollectionItem::getWorkId).collect(Collectors.toSet());
        Map<Long, Work> works = workIds.isEmpty() ? Map.of() : workMapper.selectBatchIds(workIds).stream()
                .collect(Collectors.toMap(Work::getId, Function.identity()));
        Set<Long> userIds = collections.stream().map(CuratedCollection::getOwnerId)
                .collect(Collectors.toCollection(HashSet::new));
        works.values().stream().map(Work::getUserId).filter(java.util.Objects::nonNull).forEach(userIds::add);
        Map<Long, User> users = userIds.isEmpty() ? Map.of() : userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        Map<Long, List<ItemView>> views = new HashMap<>();
        for (CuratedCollectionItem item : items) {
            Work work = works.get(item.getWorkId());
            User owner = work == null ? null : users.get(work.getUserId());
            views.computeIfAbsent(item.getCollectionId(), ignored -> new ArrayList<>())
                    .add(new ItemView(item, work, owner == null ? null : owner.getNickname()));
        }
        return new CurationData(users, views);
    }

    private List<ItemView> visibleItems(Long collectionId, CurationData data) {
        return data.items().getOrDefault(collectionId, List.of()).stream()
                .filter(view -> view.work() != null
                        && WorkService.STATUS_APPROVED.equals(view.work().getStatus()))
                .toList();
    }

    private String nickname(CurationData data, Long userId) {
        User user = data.users().get(userId);
        return user == null ? null : user.getNickname();
    }

    private CuratedCollection required(Long id) {
        CuratedCollection collection = collectionMapper.selectById(id);
        if (collection == null) throw new BizException(404, "策展不存在");
        return collection;
    }

    private void requireOwnerOrAdmin(CuratedCollection collection, CurrentUser user) {
        requireAuthenticated(user);
        if (!"ADMIN".equals(user.role()) && !user.id().equals(collection.getOwnerId())) {
            throw new BizException(403, "只能操作自己的策展");
        }
    }

    private void requireAuthenticated(CurrentUser user) {
        if (user == null || user.id() == null) {
            throw new BizException(401, "请先登录");
        }
    }

    private String normalizeStatus(String requested, String fallback) {
        String status = requested == null ? fallback : requested.trim();
        if (!STATUSES.contains(status)) {
            throw new BizException("策展状态不合法");
        }
        return status;
    }

    private String normalizeTitle(String value) {
        String title = value == null ? null : value.trim();
        if (title == null || title.isEmpty()) {
            throw new BizException("请填写策展标题");
        }
        if (title.length() > 100) {
            throw new BizException("策展标题最多 100 个字符");
        }
        return title;
    }

    private String normalizeOptional(String value, int maxLength, String fieldName) {
        if (value == null) return null;
        String normalized = value.trim();
        if (normalized.isEmpty()) return null;
        if (normalized.length() > maxLength) {
            throw new BizException(fieldName + "最多 " + maxLength + " 个字符");
        }
        return normalized;
    }

    private String normalizeCoverUrl(String value) {
        String url = normalizeOptional(value, 500, "封面地址");
        if (url == null) return null;
        try {
            URI uri = new URI(url);
            if (url.indexOf('\\') >= 0 || (uri.getPath() != null && uri.getPath().indexOf('\\') >= 0)
                    || hasRelativeSegment(uri.getPath())) {
                throw new BizException("封面地址不安全");
            }
            if (uri.isAbsolute()) {
                String scheme = uri.getScheme();
                if (!("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                        || uri.getHost() == null || uri.getUserInfo() != null) {
                    throw new BizException("封面地址仅支持 HTTP(S) 或安全相对路径");
                }
            } else if (url.startsWith("//") || uri.getRawAuthority() != null) {
                throw new BizException("封面地址不支持协议相对路径");
            }
            return url;
        } catch (URISyntaxException | IllegalArgumentException ex) {
            throw new BizException("封面地址格式不正确");
        }
    }

    private boolean hasRelativeSegment(String path) {
        if (path == null) return false;
        for (String segment : path.split("/")) {
            if (".".equals(segment) || "..".equals(segment)) return true;
        }
        return false;
    }

    private int clampSize(int size) {
        return Math.min(Math.max(size, 1), 50);
    }

    private record ItemView(CuratedCollectionItem item, Work work, String ownerNickname) {
    }

    private record CurationData(Map<Long, User> users, Map<Long, List<ItemView>> items) {
    }
}
