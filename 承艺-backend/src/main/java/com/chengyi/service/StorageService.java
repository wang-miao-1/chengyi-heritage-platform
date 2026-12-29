package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.ai.AiProperties;
import com.chengyi.common.BizException;
import com.chengyi.entity.CuratedCollection;
import com.chengyi.entity.FileAsset;
import com.chengyi.entity.Post;
import com.chengyi.entity.Work;
import com.chengyi.mapper.ArchiveMapper;
import com.chengyi.mapper.CuratedCollectionMapper;
import com.chengyi.mapper.FileAssetMapper;
import com.chengyi.mapper.PostMapper;
import com.chengyi.mapper.WorkMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.UUID;

/** 本地/MinIO 文件存储：魔数校验、UUID 命名、归属校验与受限路径解析。 */
@Service
public class StorageService {

    private static final long MAX_IMAGE_SIZE = 10L * 1024 * 1024;
    private static final String JPEG = "image/jpeg";
    private static final String PNG = "image/png";
    private static final String WEBP = "image/webp";

    private final FileAssetMapper fileAssetMapper;
    private final WorkMapper workMapper;
    private final PostMapper postMapper;
    private final ArchiveMapper archiveMapper;
    private final CuratedCollectionMapper curatedCollectionMapper;
    private final AiProperties aiProperties;
    private final MinioObjectStore objectStore;
    private final Path root;

    public StorageService(FileAssetMapper fileAssetMapper, WorkMapper workMapper, PostMapper postMapper,
                          ArchiveMapper archiveMapper, CuratedCollectionMapper curatedCollectionMapper,
                          AiProperties aiProperties,
                          ObjectProvider<MinioObjectStore> objectStoreProvider,
                          @Value("${app.storage.dir:./data/uploads}") String dir) {
        this.fileAssetMapper = fileAssetMapper;
        this.workMapper = workMapper;
        this.postMapper = postMapper;
        this.archiveMapper = archiveMapper;
        this.curatedCollectionMapper = curatedCollectionMapper;
        this.aiProperties = aiProperties;
        this.objectStore = objectStoreProvider.getIfAvailable();
        this.root = Paths.get(dir).toAbsolutePath().normalize();
    }

    public FileAsset store(MultipartFile file, Long ownerId) {
        byte[] bytes = readUpload(file, MAX_IMAGE_SIZE, "图片不能超过 10MB");
        String mime = detectImageMime(bytes);
        if (mime == null) {
            throw new BizException("仅支持 JPG / PNG / WebP 图片，文件内容与扩展名必须一致");
        }
        return storeBytes(bytes, mime, ownerId);
    }

    /** 视频只接受真实 MP4 / QuickTime / WebM 魔数，默认上限 200MB。 */
    public FileAsset storeVideo(MultipartFile file, Long ownerId) {
        byte[] bytes = readUpload(file, aiProperties.getVideoMaxBytes(),
                "视频不能超过 " + (aiProperties.getVideoMaxBytes() / 1024 / 1024) + "MB");
        String mime = detectVideoMime(bytes);
        if (mime == null) {
            throw new BizException("仅支持真实 MP4 / MOV / WebM 视频");
        }
        return storeBytes(bytes, mime, ownerId);
    }

    public FileAsset storeGeneratedImage(byte[] bytes, Long ownerId) {
        if (bytes == null || bytes.length == 0 || bytes.length > 25L * 1024 * 1024) {
            throw new BizException("生成图片为空或超过 25MB");
        }
        String mime = detectImageMime(bytes);
        if (mime == null) {
            throw new BizException("图像 Provider 返回的内容不是有效 JPG / PNG / WebP");
        }
        return storeBytes(bytes, mime, ownerId);
    }

    public FileAsset storeGeneratedAudio(byte[] bytes, Long ownerId) {
        if (bytes == null || bytes.length == 0 || bytes.length > 25L * 1024 * 1024) {
            throw new BizException("生成音频为空或超过 25MB");
        }
        String mime = detectAudioMime(bytes);
        if (mime == null) {
            throw new BizException("TTS Provider 返回的内容不是有效音频");
        }
        return storeBytes(bytes, mime, ownerId);
    }

    public FileAsset requireOwned(Long id, Long ownerId) {
        FileAsset asset = get(id);
        if (asset.getOwnerId() == null || !asset.getOwnerId().equals(ownerId)) {
            throw new BizException(403, "只能使用自己上传的文件");
        }
        return asset;
    }

    public FileAsset get(Long id) {
        if (id == null) {
            throw new BizException(404, "文件不存在");
        }
        FileAsset asset = fileAssetMapper.selectById(id);
        if (asset == null) {
            throw new BizException(404, "文件不存在");
        }
        return asset;
    }

    public byte[] read(FileAsset asset) {
        if (objectStore != null) {
            return objectStore.read(asset.getPath());
        }
        try {
            return Files.readAllBytes(resolvePath(asset));
        } catch (IOException ex) {
            throw new BizException(404, "文件已丢失");
        }
    }

    /** 本地存储路径解析；对象存储统一通过 read 获取字节，避免隐式下载和临时文件泄漏。 */
    public Path resolvePath(FileAsset asset) {
        if (objectStore != null) {
            throw new BizException(400, "MinIO 文件请通过 read 方法读取");
        }
        Path path = root.resolve(asset.getPath()).normalize();
        if (!path.startsWith(root)) {
            throw new BizException(403, "非法文件路径");
        }
        if (!Files.isRegularFile(path)) {
            throw new BizException(404, "文件已丢失");
        }
        return path;
    }

    public FileAsset getBySha(String sha256) {
        return fileAssetMapper.selectOne(Wrappers.<FileAsset>lambdaQuery()
                .eq(FileAsset::getSha256, sha256).last("limit 1"));
    }

    public boolean canReadAnonymously(FileAsset asset) {
        boolean usedByApprovedWork = workMapper.selectCount(Wrappers.<Work>lambdaQuery()
                .eq(Work::getImageFileId, asset.getId())
                .eq(Work::getStatus, WorkService.STATUS_APPROVED)) > 0;
        if (usedByApprovedWork) {
            return true;
        }
        String url = "/api/files/" + asset.getId();
        boolean usedByPublishedPost = postMapper.selectCount(Wrappers.<Post>lambdaQuery()
                .eq(Post::getStatus, PostService.STATUS_PUBLISHED)
                .and(reference -> reference
                        .like(Post::getImageUrls, "\"" + url + "\"")
                        .or().eq(Post::getImageUrls, url)
                        .or().likeRight(Post::getImageUrls, url + ",")
                        .or().like(Post::getImageUrls, "," + url + ",")
                        .or().likeLeft(Post::getImageUrls, "," + url))) > 0;
        if (usedByPublishedPost) {
            return true;
        }
        boolean usedByPublishedCuration = curatedCollectionMapper.selectCount(
                Wrappers.<CuratedCollection>lambdaQuery()
                        .eq(CuratedCollection::getStatus, CurationService.STATUS_PUBLISHED)
                        .eq(CuratedCollection::getCoverUrl, url)) > 0;
        if (usedByPublishedCuration) {
            return true;
        }
        return archiveMapper.countPublishedFileReferences(asset.getId(), url,
                "%\"" + url + "\"%", "%src=\"" + url + "\"%", "%src='" + url + "'%") > 0;
    }

    private FileAsset storeBytes(byte[] bytes, String mime, Long ownerId) {
        String sha256 = sha256(bytes);
        FileAsset exists = fileAssetMapper.selectOne(Wrappers.<FileAsset>lambdaQuery()
                .eq(FileAsset::getOwnerId, ownerId)
                .eq(FileAsset::getSha256, sha256).last("limit 1"));
        if (exists != null) {
            return exists;
        }

        String month = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        String ext = extension(mime);
        String fileName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        String objectName = month + "/" + fileName;
        if (objectStore != null) {
            objectStore.put(objectName, bytes, mime);
        } else {
            try {
                Path targetDir = root.resolve(month).normalize();
                if (!targetDir.startsWith(root)) {
                    throw new BizException(403, "非法存储路径");
                }
                Files.createDirectories(targetDir);
                Files.write(targetDir.resolve(fileName), bytes, StandardOpenOption.CREATE_NEW);
            } catch (IOException ex) {
                throw new BizException("保存文件失败");
            }
        }

        FileAsset asset = new FileAsset();
        asset.setOwnerId(ownerId);
        asset.setPath(objectName);
        asset.setUrl("");
        asset.setMime(mime);
        asset.setSize((long) bytes.length);
        asset.setSha256(sha256);
        asset.setIsPublic(0);
        fileAssetMapper.insert(asset);
        asset.setUrl("/api/files/" + asset.getId());
        fileAssetMapper.updateById(asset);
        return asset;
    }

    private byte[] readUpload(MultipartFile file, long maxSize, String sizeMessage) {
        if (file == null || file.isEmpty()) {
            throw new BizException("请选择要上传的文件");
        }
        if (file.getSize() > maxSize) {
            throw new BizException(sizeMessage);
        }
        try {
            byte[] bytes = file.getBytes();
            if (bytes.length > maxSize) {
                throw new BizException(sizeMessage);
            }
            return bytes;
        } catch (IOException ex) {
            throw new BizException("读取上传文件失败");
        }
    }

    private String detectImageMime(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return JPEG;
        }
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return PNG;
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return WEBP;
        }
        return null;
    }

    private String detectVideoMime(byte[] b) {
        if (b.length >= 12 && b[4] == 'f' && b[5] == 't' && b[6] == 'y' && b[7] == 'p') {
            String brand = new String(b, 8, 4, java.nio.charset.StandardCharsets.US_ASCII);
            return "qt  ".equals(brand) ? "video/quicktime" : "video/mp4";
        }
        if (b.length >= 4 && (b[0] & 0xFF) == 0x1A && (b[1] & 0xFF) == 0x45
                && (b[2] & 0xFF) == 0xDF && (b[3] & 0xFF) == 0xA3) {
            return "video/webm";
        }
        return null;
    }

    private String detectAudioMime(byte[] b) {
        if (b.length >= 3 && b[0] == 'I' && b[1] == 'D' && b[2] == '3') {
            return "audio/mpeg";
        }
        if (b.length >= 2 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xE0) == 0xE0) {
            return "audio/mpeg";
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'A' && b[10] == 'V' && b[11] == 'E') {
            return "audio/wav";
        }
        if (b.length >= 4 && b[0] == 'O' && b[1] == 'g' && b[2] == 'g' && b[3] == 'S') {
            return "audio/ogg";
        }
        return null;
    }

    private String extension(String mime) {
        return switch (mime) {
            case PNG -> "png";
            case WEBP -> "webp";
            case JPEG -> "jpg";
            case "video/mp4" -> "mp4";
            case "video/quicktime" -> "mov";
            case "video/webm" -> "webm";
            case "audio/wav" -> "wav";
            case "audio/ogg" -> "ogg";
            case "audio/mpeg" -> "mp3";
            default -> throw new BizException("不支持的文件类型");
        };
    }

    private String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (Exception ex) {
            throw new BizException("计算文件摘要失败");
        }
    }
}
