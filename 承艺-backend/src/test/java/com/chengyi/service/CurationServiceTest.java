package com.chengyi.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chengyi.common.BizException;
import com.chengyi.dto.CuratedCollectionItemRequest;
import com.chengyi.dto.CuratedCollectionItemsRequest;
import com.chengyi.dto.CuratedCollectionRequest;
import com.chengyi.dto.CuratedCollectionVO;
import com.chengyi.dto.PageResult;
import com.chengyi.dto.PublicCurationDetailVO;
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
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CurationServiceTest {
    private static final CurrentUser OWNER = new CurrentUser(9L, "LEARNER");
    private static final CurrentUser OTHER = new CurrentUser(8L, "LEARNER");
    private static final CurrentUser ADMIN = new CurrentUser(1L, "ADMIN");

    @Mock private CuratedCollectionMapper collectionMapper;
    @Mock private CuratedCollectionItemMapper itemMapper;
    @Mock private WorkMapper workMapper;
    @Mock private UserMapper userMapper;
    @InjectMocks private CurationService curationService;

    @BeforeEach
    void setUp() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, CuratedCollection.class);
        TableInfoHelper.initTableInfo(assistant, CuratedCollectionItem.class);
    }

    @Test
    void anyAuthenticatedUserCanCreateOwnedDraftWithTimestamps() {
        doAnswer(invocation -> {
            CuratedCollection saved = invocation.getArgument(0);
            saved.setId(3L);
            return 1;
        }).when(collectionMapper).insert(any(CuratedCollection.class));
        when(itemMapper.selectList(any())).thenReturn(List.of());
        when(userMapper.selectBatchIds(any())).thenReturn(List.of(user(9L, "策展人")));

        CuratedCollectionVO result = curationService.create(OWNER,
                request("  剪纸专题  ", "  公开展示  ", "/uploads/covers/paper.jpg", null, null));

        ArgumentCaptor<CuratedCollection> captor = ArgumentCaptor.forClass(CuratedCollection.class);
        verify(collectionMapper).insert(captor.capture());
        CuratedCollection saved = captor.getValue();
        assertEquals(9L, saved.getOwnerId());
        assertEquals("剪纸专题", saved.getTitle());
        assertEquals("公开展示", saved.getDescription());
        assertEquals(CurationService.STATUS_DRAFT, saved.getStatus());
        assertNull(saved.getPublishedAt());
        assertNotNull(saved.getCreatedAt());
        assertEquals(saved.getCreatedAt(), saved.getUpdatedAt());
        assertEquals(3L, result.id());
        verifyNoInteractions(workMapper);
    }

    @Test
    void guestCannotPreviewAndOtherUserCannotEditOrDelete() {
        when(collectionMapper.selectById(3L)).thenReturn(collection(3L, 9L, CurationService.STATUS_DRAFT));

        BizException guest = assertThrows(BizException.class, () -> curationService.detail(3L, null));
        BizException edit = assertThrows(BizException.class,
                () -> curationService.update(3L, OTHER, request("越权", null, null, null, null)));
        BizException delete = assertThrows(BizException.class, () -> curationService.delete(3L, OTHER));

        assertEquals(401, guest.getCode());
        assertEquals(403, edit.getCode());
        assertEquals(403, delete.getCode());
        verify(collectionMapper, never()).updateById(any(CuratedCollection.class));
        verify(collectionMapper, never()).deleteById(anyLong());
        verify(itemMapper, never()).delete(any());
    }

    @Test
    void administratorCanDeleteAnotherUsersCollectionAndItems() {
        when(collectionMapper.selectById(3L)).thenReturn(collection(3L, 9L, CurationService.STATUS_PUBLISHED));

        curationService.delete(3L, ADMIN);

        verify(itemMapper).delete(any());
        verify(collectionMapper).deleteById(3L);
    }

    @Test
    void ownerCanDeleteCollectionAndItems() {
        when(collectionMapper.selectById(3L)).thenReturn(collection(3L, 9L, CurationService.STATUS_DRAFT));

        curationService.delete(3L, OWNER);

        verify(itemMapper).delete(any());
        verify(collectionMapper).deleteById(3L);
    }

    @Test
    void pendingWorkCannotBePublished() {
        when(collectionMapper.selectById(3L)).thenReturn(collection(3L, 9L, CurationService.STATUS_DRAFT));
        when(itemMapper.selectList(any())).thenReturn(List.of(item(3L, 10L, 0, "备注")));
        when(workMapper.selectBatchIds(any())).thenReturn(List.of(work(10L, 100L, "PENDING")));

        BizException error = assertThrows(BizException.class, () -> curationService.publish(3L, OWNER));

        assertEquals(409, error.getCode());
        verify(collectionMapper, never()).updateById(any(CuratedCollection.class));
    }

    @Test
    void publishingRequiresAtLeastOneWork() {
        when(collectionMapper.selectById(3L)).thenReturn(collection(3L, 9L, CurationService.STATUS_DRAFT));
        when(itemMapper.selectList(any())).thenReturn(List.of());

        BizException error = assertThrows(BizException.class, () -> curationService.publish(3L, OWNER));

        assertEquals(409, error.getCode());
        verifyNoInteractions(workMapper);
        verify(collectionMapper, never()).updateById(any(CuratedCollection.class));
    }

    @Test
    void publishSetsPublishedAtAndUnpublishClearsIt() {
        CuratedCollection collection = collection(3L, 9L, CurationService.STATUS_DRAFT);
        CuratedCollectionItem stored = item(3L, 10L, 0, "备注");
        Work approved = work(10L, 100L, "APPROVED");
        when(collectionMapper.selectById(3L)).thenReturn(collection);
        when(itemMapper.selectList(any())).thenReturn(List.of(stored));
        when(workMapper.selectBatchIds(any())).thenReturn(List.of(approved));
        when(userMapper.selectBatchIds(any())).thenReturn(List.of(user(9L, "策展人"), user(100L, "作者")));

        CuratedCollectionVO published = curationService.publish(3L, OWNER);
        assertEquals(CurationService.STATUS_PUBLISHED, published.status());
        assertNotNull(published.publishedAt());
        LocalDateTime firstPublishedAt = published.publishedAt();

        CuratedCollectionVO draft = curationService.unpublish(3L, OWNER);
        assertEquals(CurationService.STATUS_DRAFT, draft.status());
        assertNull(draft.publishedAt());
        assertTrue(draft.updatedAt().isAfter(collection.getCreatedAt())
                || draft.updatedAt().isEqual(collection.getCreatedAt()));
        assertTrue(firstPublishedAt.isBefore(draft.updatedAt())
                || firstPublishedAt.isEqual(draft.updatedAt()));
    }

    @Test
    void duplicateWorksAreRejectedBeforeReplacement() {
        when(collectionMapper.selectById(3L)).thenReturn(collection(3L, 9L, CurationService.STATUS_DRAFT));
        CuratedCollectionItemsRequest request = new CuratedCollectionItemsRequest(List.of(
                new CuratedCollectionItemRequest(10L, "第一件"),
                new CuratedCollectionItemRequest(10L, "重复")));

        BizException error = assertThrows(BizException.class,
                () -> curationService.replaceItems(3L, OWNER, request));

        assertEquals(400, error.getCode());
        verify(itemMapper, never()).delete(any());
        verifyNoInteractions(workMapper);
    }

    @Test
    void replacementPersistsRequestOrderAndAllowsOtherAuthorsApprovedWorks() {
        when(collectionMapper.selectById(3L)).thenReturn(collection(3L, 9L, CurationService.STATUS_DRAFT));
        Work work20 = work(20L, 100L, "APPROVED");
        Work work10 = work(10L, 101L, "APPROVED");
        when(workMapper.selectBatchIds(any())).thenReturn(List.of(work10, work20));
        List<CuratedCollectionItem> store = new ArrayList<>();
        doAnswer(invocation -> {
            CuratedCollectionItem item = invocation.getArgument(0);
            item.setId((long) store.size() + 1);
            store.add(item);
            return 1;
        }).when(itemMapper).insert(any(CuratedCollectionItem.class));
        when(itemMapper.selectList(any())).thenReturn(store);
        when(userMapper.selectBatchIds(any())).thenReturn(List.of(
                user(9L, "策展人"), user(100L, "作者甲"), user(101L, "作者乙")));

        CuratedCollectionVO result = curationService.replaceItems(3L, OWNER,
                new CuratedCollectionItemsRequest(List.of(
                        new CuratedCollectionItemRequest(20L, "  先展示  "),
                        new CuratedCollectionItemRequest(10L, null))));

        assertEquals(List.of(20L, 10L), result.items().stream().map(item -> item.id()).toList());
        assertEquals(List.of(0, 1), result.items().stream().map(item -> item.sortOrder()).toList());
        assertEquals("先展示", result.items().get(0).note());
        assertEquals("作者甲", result.items().get(0).ownerNickname());
        ArgumentCaptor<CuratedCollectionItem> captor = ArgumentCaptor.forClass(CuratedCollectionItem.class);
        verify(itemMapper, times(2)).insert(captor.capture());
        assertEquals(List.of(20L, 10L), captor.getAllValues().stream()
                .map(CuratedCollectionItem::getWorkId).toList());
        verify(itemMapper).delete(any());
    }

    @Test
    void publicDetailFiltersDownedWorksAndKeepsStoredOrder() {
        when(collectionMapper.selectById(3L)).thenReturn(collection(3L, 9L, CurationService.STATUS_PUBLISHED));
        when(itemMapper.selectList(any())).thenReturn(List.of(
                item(3L, 10L, 0, "一"), item(3L, 11L, 1, "下架"), item(3L, 12L, 2, "二")));
        when(workMapper.selectBatchIds(any())).thenReturn(List.of(
                work(12L, 102L, "APPROVED"), work(11L, 101L, "REJECTED"), work(10L, 100L, "APPROVED")));
        when(userMapper.selectBatchIds(any())).thenReturn(List.of(
                user(9L, "策展人"), user(100L, "作者甲"), user(101L, "作者乙"), user(102L, "作者丙")));

        PublicCurationDetailVO result = curationService.publicDetail(3L);

        assertEquals(List.of(10L, 12L), result.items().stream().map(item -> item.id()).toList());
        assertEquals(2, result.itemCount());
        assertEquals(List.of("一", "二"), result.items().stream().map(item -> item.note()).toList());
    }

    @Test
    void draftCannotBeReadThroughPublicDetail() {
        when(collectionMapper.selectById(3L)).thenReturn(collection(3L, 9L, CurationService.STATUS_DRAFT));

        BizException error = assertThrows(BizException.class, () -> curationService.publicDetail(3L));

        assertEquals(404, error.getCode());
        verifyNoInteractions(itemMapper, workMapper, userMapper);
    }

    @Test
    void publicPageQueriesOnlyPublishedAndCountsOnlyApprovedWorks() {
        CuratedCollection published = collection(3L, 9L, CurationService.STATUS_PUBLISHED);
        Page<CuratedCollection> page = new Page<>(2, 5);
        page.setRecords(List.of(published));
        page.setTotal(11);
        when(collectionMapper.selectPage(any(), any())).thenReturn(page);
        when(itemMapper.selectList(any())).thenReturn(List.of(
                item(3L, 10L, 0, null), item(3L, 11L, 1, null)));
        when(workMapper.selectBatchIds(any())).thenReturn(List.of(
                work(10L, 100L, "APPROVED"), work(11L, 101L, "PENDING")));
        when(userMapper.selectBatchIds(any())).thenReturn(List.of(
                user(9L, "策展人"), user(100L, "作者甲"), user(101L, "作者乙")));

        PageResult<PublicCurationSummaryVO> result = curationService.publicPage(2, 5);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<CuratedCollection>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(collectionMapper).selectPage(any(), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(captor.getValue().getParamNameValuePairs().containsValue(CurationService.STATUS_PUBLISHED));
        assertTrue(sql.contains("status"));
        assertEquals(11, result.total());
        assertEquals(2, result.page());
        assertEquals(1, result.records().get(0).itemCount());
        assertEquals("策展人", result.records().get(0).ownerNickname());
    }

    @Test
    void itemLimitAndTextBoundariesAreEnforced() {
        List<CuratedCollectionItemRequest> fiftyOne = LongStream.rangeClosed(1, 51)
                .mapToObj(id -> new CuratedCollectionItemRequest(id, null)).toList();
        assertThrows(BizException.class, () -> curationService.create(OWNER,
                request("标题", null, null, "DRAFT", fiftyOne)));
        assertThrows(BizException.class, () -> curationService.create(OWNER,
                request(" ", null, null, "DRAFT", null)));
        assertThrows(BizException.class, () -> curationService.create(OWNER,
                request("标".repeat(101), null, null, "DRAFT", null)));
        assertThrows(BizException.class, () -> curationService.create(OWNER,
                request("标题", "长".repeat(2001), null, "DRAFT", null)));
        verifyNoInteractions(collectionMapper, itemMapper, workMapper, userMapper);
    }

    @Test
    void publishedCreationRequiresAtLeastOneWork() {
        BizException error = assertThrows(BizException.class, () -> curationService.create(OWNER,
                request("标题", null, null, "PUBLISHED", List.of())));

        assertEquals(409, error.getCode());
        verifyNoInteractions(collectionMapper, itemMapper, workMapper, userMapper);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "javascript:alert(1)", "data:image/svg+xml;base64,AA==", "//evil.example/a.jpg",
            "/uploads/../secret.jpg", "uploads/%2e%2e/secret.jpg", "ftp://example.com/a.jpg",
            "https://user:password@example.com/a.jpg", "https:///missing-host.jpg"
    })
    void unsafeCoverUrlsAreRejected(String coverUrl) {
        assertThrows(BizException.class, () -> curationService.create(OWNER,
                request("标题", null, coverUrl, "DRAFT", null)));
        verifyNoInteractions(collectionMapper, itemMapper, workMapper, userMapper);
    }

    private CuratedCollectionRequest request(String title, String description, String coverUrl,
                                              String status, List<CuratedCollectionItemRequest> items) {
        return new CuratedCollectionRequest(title, description, coverUrl, status, items);
    }

    private CuratedCollection collection(Long id, Long ownerId, String status) {
        CuratedCollection collection = new CuratedCollection();
        collection.setId(id);
        collection.setOwnerId(ownerId);
        collection.setTitle("专题");
        collection.setDescription("描述");
        collection.setStatus(status);
        collection.setCreatedAt(LocalDateTime.now().minusDays(1));
        collection.setUpdatedAt(collection.getCreatedAt());
        collection.setPublishedAt(CurationService.STATUS_PUBLISHED.equals(status)
                ? collection.getCreatedAt().plusHours(1) : null);
        return collection;
    }

    private CuratedCollectionItem item(Long collectionId, Long workId, int sortOrder, String note) {
        CuratedCollectionItem item = new CuratedCollectionItem();
        item.setId(workId + 1000);
        item.setCollectionId(collectionId);
        item.setWorkId(workId);
        item.setSortOrder(sortOrder);
        item.setNote(note);
        return item;
    }

    private Work work(Long id, Long ownerId, String status) {
        Work work = new Work();
        work.setId(id);
        work.setUserId(ownerId);
        work.setTitle("作品" + id);
        work.setImageUrl("/works/" + id + ".jpg");
        work.setStatus(status);
        return work;
    }

    private User user(Long id, String nickname) {
        User user = new User();
        user.setId(id);
        user.setNickname(nickname);
        return user;
    }
}
