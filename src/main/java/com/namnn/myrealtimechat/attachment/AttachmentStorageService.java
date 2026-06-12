package com.namnn.myrealtimechat.attachment;

import com.namnn.myrealtimechat.config.ChatProperties;
import io.minio.*;
import io.minio.http.Method;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class AttachmentStorageService {
    private final ChatProperties properties;
    private final MinioClient storageClient;
    private final MinioClient publicClient;
    private volatile boolean bucketReady;

    public AttachmentStorageService(ChatProperties properties) {
        this.properties = properties;
        this.storageClient = client(properties.storage().endpoint());
        this.publicClient = client(properties.storage().publicEndpoint());
    }

    public void put(String objectKey, InputStream inputStream, long size, String contentType) {
        ensureBucket();
        try {
            storageClient.putObject(PutObjectArgs.builder()
                    .bucket(properties.storage().bucket())
                    .object(objectKey)
                    .stream(inputStream, size, -1)
                    .contentType(contentType)
                    .build());
        } catch (Exception exception) {
            throw new IllegalStateException("Could not store attachment", exception);
        }
    }

    public void remove(String objectKey) {
        try {
            storageClient.removeObject(RemoveObjectArgs.builder()
                    .bucket(properties.storage().bucket())
                    .object(objectKey)
                    .build());
        } catch (Exception exception) {
            log.warn("Could not remove orphaned attachment object key={}", objectKey);
        }
    }

    public String presignedGet(String objectKey) {
        try {
            return publicClient.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(Method.GET)
                    .bucket(properties.storage().bucket())
                    .object(objectKey)
                    .expiry(properties.storage().presignedExpirySeconds(), TimeUnit.SECONDS)
                    .build());
        } catch (Exception exception) {
            throw new IllegalStateException("Could not create attachment URL", exception);
        }
    }

    private MinioClient client(String endpoint) {
        return MinioClient.builder()
                .endpoint(endpoint)
                .credentials(
                        properties.storage().accessKey(),
                        properties.storage().secretKey()
                )
                .build();
    }

    private synchronized void ensureBucket() {
        if (bucketReady) {
            return;
        }
        try {
            boolean exists = storageClient.bucketExists(BucketExistsArgs.builder()
                    .bucket(properties.storage().bucket())
                    .build());
            if (!exists) {
                storageClient.makeBucket(MakeBucketArgs.builder()
                        .bucket(properties.storage().bucket())
                        .build());
            }
            bucketReady = true;
        } catch (Exception exception) {
            throw new IllegalStateException("Could not initialize attachment bucket", exception);
        }
    }
}
