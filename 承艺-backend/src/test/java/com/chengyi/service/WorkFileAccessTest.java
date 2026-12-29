package com.chengyi.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.chengyi.ai.AiProperties;
import com.chengyi.common.BizException;
import com.chengyi.controller.FileController;
import com.chengyi.dto.CreateWorkRequest;
import com.chengyi.entity.FileAsset;
import com.chengyi.entity.Post;
import com.chengyi.entity.User;
import com.chengyi.entity.Work;
import com.chengyi.mapper.ArchiveMapper;
import com.chengyi.mapper.CourseChapterMapper;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.CuratedCollectionMapper;
import com.chengyi.mapper.FileAssetMapper;
import com.chengyi.mapper.PostMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.mapper.WorkMapper;
import com.chengyi.security.CurrentUser;
import com.chengyi.security.UserContext;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkFileAccessTest {

    private static final byte[] IMAGE = {(byte) 0x89, 'P', 'N', 'G'};
    private static final CurrentUser OWNER = new CurrentUser(9L, "LEARNER");

    @Mock private FileAssetMapper fileAssetMapper;
    @Mock private WorkMapper workMapper;
    @Mock private PostMapper postMapper;
    @Mock private ArchiveMapper archiveMapper;
    @Mock private CuratedCollectionMapper curatedCollectionMapper;
    @Mock private UserMapper userMapper;
    @Mock private CourseMapper courseMapper;
    @Mock private CourseChapterMapper chapterMapper;
    @Mock private AiProperties aiProperties;
    @Mock private ObjectProvider<MinioObjectStore> objectStoreProvider;
    @Mock private PointsService pointsService;

    @TempDir Path tempDir;

    private final List<Work> works = new ArrayList<>();
    private final List<Post> posts = new ArrayList<>();
    private FileAsset asset;
    private StorageService storageService;
    private WorkService workService;
    private FileController fileController;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), Work.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), Post.class);
        asset = asset(10L);
        asset.setIsPublic(1);
        lenient().when(fileAssetMapper.selectById(asset.getId())).thenReturn(asset);
        when(objectStoreProvider.getIfAvailable()).thenReturn(null);
        lenient().when(workMapper.selectCount(any())).thenAnswer(invocation -> works.stream()
                .filter(work -> work.getDeleted() == null || work.getDeleted() == 0)
                .filter(work -> asset.getId().equals(work.getImageFileId()))
                .filter(work -> WorkService.STATUS_APPROVED.equals(work.getStatus()))
                .count());
        lenient().when(postMapper.selectCount(any())).thenAnswer(invocation -> posts.stream()
                .filter(post -> post.getDeleted() == null || post.getDeleted() == 0)
                .filter(post -> PostService.STATUS_PUBLISHED.equals(post.getStatus()))
                .filter(this::postReferencesAsset)
                .count());
        lenient().when(curatedCollectionMapper.selectCount(any())).thenReturn(0L);
        storageService = new StorageService(fileAssetMapper, workMapper, postMapper, archiveMapper,
                curatedCollectionMapper, aiProperties, objectStoreProvider, tempDir.toString());
        workService = new WorkService(workMapper, archiveMapper, userMapper, courseMapper, chapterMapper,
                storageService, event -> { }, pointsService);
        fileController = new FileController(storageService, new ImageThumbnailService(storageService));
        UserContext.clear();
    }

    @AfterEach
    void clearUserContext() {
        UserContext.clear();
        works.clear();
        posts.clear();
    }

    @Test
    void editingApprovedWorkBackToPendingRevokesOldFile() {
        Work work = work(1L, asset.getId());
        works.add(work);
        FileAsset replacement = asset(11L);
        when(workMapper.selectById(work.getId())).thenReturn(work);
        when(fileAssetMapper.selectById(replacement.getId())).thenReturn(replacement);
        User author = author();
        when(userMapper.selectById(OWNER.id())).thenReturn(author);
        when(userMapper.selectBatchIds(any())).thenReturn(List.of(author));

        workService.update(work.getId(), OWNER, request(replacement.getId()));

        assertEquals(WorkService.STATUS_PENDING, work.getStatus());
        assertAnonymousReadDenied();
    }

    @Test
    void deletingOnlyApprovedWorkRevokesFile() {
        Work work = work(1L, asset.getId());
        works.add(work);
        when(workMapper.selectById(work.getId())).thenReturn(work);
        markDeletedOnDelete();

        workService.delete(work.getId(), OWNER);

        assertAnonymousReadDenied();
    }

    @Test
    void sharedFileStaysPublicUntilLastApprovedWorkIsDeleted() throws Exception {
        Work first = work(1L, asset.getId());
        Work second = work(2L, asset.getId());
        works.add(first);
        works.add(second);
        when(workMapper.selectById(anyLong())).thenAnswer(invocation -> works.stream()
                .filter(work -> work.getId().equals(invocation.getArgument(0)))
                .findFirst().orElse(null));
        markDeletedOnDelete();
        Files.write(tempDir.resolve(asset.getPath()), IMAGE);

        workService.delete(first.getId(), OWNER);
        ResponseEntity<byte[]> response = fileController.read(asset.getId(), null);

        assertArrayEquals(IMAGE, response.getBody());
        workService.delete(second.getId(), OWNER);
        assertAnonymousReadDenied();
    }

    @Test
    void withdrawnWorkUsesSameDynamicAuthorizationWithMinio() {
        MinioObjectStore objectStore = mock(MinioObjectStore.class);
        when(objectStoreProvider.getIfAvailable()).thenReturn(objectStore);
        lenient().when(curatedCollectionMapper.selectCount(any())).thenReturn(0L);
        storageService = new StorageService(fileAssetMapper, workMapper, postMapper, archiveMapper,
                curatedCollectionMapper, aiProperties, objectStoreProvider, tempDir.toString());
        fileController = new FileController(storageService, new ImageThumbnailService(storageService));
        Work work = work(1L, asset.getId());
        works.add(work);
        when(objectStore.read(asset.getPath())).thenReturn(IMAGE);

        ResponseEntity<byte[]> response = fileController.read(asset.getId(), null);
        assertArrayEquals(IMAGE, response.getBody());

        work.setStatus(WorkService.STATUS_REJECTED);
        assertAnonymousReadDenied();
        verify(objectStore, times(1)).read(asset.getPath());
    }

    @Test
    void postImageAccessFollowsPublicationStateAndLogicalDeletion() throws Exception {
        Post post = post("[\"/api/files/10\"]");
        posts.add(post);
        Files.write(tempDir.resolve(asset.getPath()), IMAGE);

        ResponseEntity<byte[]> response = fileController.read(asset.getId(), null);
        assertArrayEquals(IMAGE, response.getBody());

        post.setStatus(PostService.STATUS_HIDDEN);
        assertAnonymousReadDenied();
        post.setStatus(PostService.STATUS_PENDING);
        assertAnonymousReadDenied();
        post.setStatus(PostService.STATUS_PUBLISHED);
        post.setDeleted(1);
        assertAnonymousReadDenied();
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void postImageMatchingDoesNotConfuseIdOneWithIdTen() {
        asset = asset(1L);
        posts.add(post("[\"/api/files/10\"]"));

        assertFalse(storageService.canReadAnonymously(asset));

        ArgumentCaptor<Wrapper<Post>> captor = ArgumentCaptor.forClass((Class) Wrapper.class);
        verify(postMapper).selectCount(captor.capture());
        LambdaQueryWrapper<Post> query = (LambdaQueryWrapper<Post>) captor.getValue();
        assertTrue(query.getSqlSegment().contains("image_urls"));
        assertTrue(query.getSqlSegment().contains("status"));
        assertTrue(query.getParamNameValuePairs().values().containsAll(List.of(
                PostService.STATUS_PUBLISHED,
                "%\"/api/files/1\"%",
                "/api/files/1",
                "/api/files/1,%",
                "%,/api/files/1,%",
                "%,/api/files/1")));
        assertFalse(query.getParamNameValuePairs().containsValue("%/api/files/1%"));
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void anonymousAuthorizationFiltersFileAndApprovedStatus() {
        assertFalse(storageService.canReadAnonymously(asset));

        ArgumentCaptor<Wrapper<Work>> captor = ArgumentCaptor.forClass((Class) Wrapper.class);
        verify(workMapper).selectCount(captor.capture());
        LambdaQueryWrapper<Work> query = (LambdaQueryWrapper<Work>) captor.getValue();
        assertTrue(query.getSqlSegment().contains("image_file_id"));
        assertTrue(query.getSqlSegment().contains("status"));
        assertTrue(query.getParamNameValuePairs().containsValue(asset.getId()));
        assertTrue(query.getParamNameValuePairs().containsValue(WorkService.STATUS_APPROVED));
    }

    @Test
    void archiveFileAccessFollowsPublicationAndUsesExactReferencePatterns() {
        asset = asset(1L);
        when(archiveMapper.countPublishedFileReferences(anyLong(), anyString(), anyString(),
                anyString(), anyString())).thenReturn(1L, 0L);

        assertTrue(storageService.canReadAnonymously(asset));
        assertFalse(storageService.canReadAnonymously(asset));

        verify(archiveMapper, times(2)).countPublishedFileReferences(eq(1L), eq("/api/files/1"),
                eq("%\"/api/files/1\"%"), eq("%src=\"/api/files/1\"%"),
                eq("%src='/api/files/1'%"));
    }

    @Test
    void archiveAuthorizationSqlRequiresPublishedNotDeletedArchiveAndChecksSteps() throws Exception {
        String sql = String.join(" ", ArchiveMapper.class.getMethod("countPublishedFileReferences",
                        Long.class, String.class, String.class, String.class, String.class)
                .getAnnotation(org.apache.ibatis.annotations.Select.class).value());

        assertTrue(sql.contains("a.deleted = 0"));
        assertTrue(sql.contains("a.status = 'PUBLISHED'"));
        assertTrue(sql.contains("archive_step"));
        assertTrue(sql.contains("s.media_file_id"));
    }

    private boolean postReferencesAsset(Post post) {
        String url = "/api/files/" + asset.getId();
        String imageUrls = post.getImageUrls();
        return imageUrls != null && (imageUrls.contains("\"" + url + "\"")
                || List.of(imageUrls.split(",", -1)).contains(url));
    }

    private Post post(String imageUrls) {
        Post post = new Post();
        post.setUserId(OWNER.id());
        post.setImageUrls(imageUrls);
        post.setStatus(PostService.STATUS_PUBLISHED);
        post.setDeleted(0);
        return post;
    }

    private void markDeletedOnDelete() {
        doAnswer(invocation -> {
            Long id = invocation.getArgument(0);
            works.stream().filter(work -> work.getId().equals(id)).findFirst()
                    .ifPresent(work -> work.setDeleted(1));
            return 1;
        }).when(workMapper).deleteById(anyLong());
    }

    private void assertAnonymousReadDenied() {
        BizException error = assertThrows(BizException.class, () -> fileController.read(asset.getId(), null));
        assertEquals(401, error.getCode());
    }

    private CreateWorkRequest request(Long fileId) {
        return new CreateWorkRequest("更新作品", fileId, null, null, null, "LEARNER_PRACTICE", null, null);
    }

    private Work work(Long id, Long fileId) {
        Work work = new Work();
        work.setId(id);
        work.setUserId(OWNER.id());
        work.setImageFileId(fileId);
        work.setTitle("剪纸作品");
        work.setStatus(WorkService.STATUS_APPROVED);
        work.setTag("LEARNER_PRACTICE");
        work.setLikeCount(0);
        work.setViewCount(0);
        work.setDeleted(0);
        return work;
    }

    private FileAsset asset(Long id) {
        FileAsset file = new FileAsset();
        file.setId(id);
        file.setOwnerId(OWNER.id());
        file.setPath("image-" + id + ".png");
        file.setUrl("/api/files/" + id);
        file.setMime("image/png");
        file.setSize((long) IMAGE.length);
        file.setIsPublic(0);
        return file;
    }

    private User author() {
        User user = new User();
        user.setId(OWNER.id());
        user.setRole(OWNER.role());
        user.setNickname("学习者");
        return user;
    }
}
