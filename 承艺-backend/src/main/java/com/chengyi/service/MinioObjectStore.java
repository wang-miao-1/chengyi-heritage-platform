package com.chengyi.service;

import com.chengyi.common.BizException;
import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

/** MinIO 对象存储；仅在 STORAGE_TYPE=minio 时启用。 */
@Service
@ConditionalOnProperty(prefix = "app.storage", name = "type", havingValue = "minio")
public class MinioObjectStore {

    private final MinioClient client;
    private final String bucket;

    public MinioObjectStore(MinioClient client,
                            @Value("${app.storage.minio.bucket}") String bucket) {
        this.client = client;
        this.bucket = bucket;
    }

    @PostConstruct
    public void ensureBucket() {
        try {
            if (!client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
                client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
            }
        } catch (Exception ex) {
            throw new IllegalStateException("MinIO 存储桶初始化失败", ex);
        }
    }

    public void put(String objectName, byte[] bytes, String mime) {
        try (InputStream input = new ByteArrayInputStream(bytes)) {
            client.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectName)
                    .stream(input, bytes.length, -1)
                    .contentType(mime)
                    .build());
        } catch (Exception ex) {
            throw new BizException(503, "对象存储写入失败");
        }
    }

    public byte[] read(String objectName) {
        try (InputStream input = client.getObject(GetObjectArgs.builder()
                .bucket(bucket)
                .object(objectName)
                .build())) {
            return input.readAllBytes();
        } catch (Exception ex) {
            throw new BizException(404, "对象存储文件不存在或暂不可读");
        }
    }
}
