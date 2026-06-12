package com.namnn.myrealtimechat.attachment;

public record AttachmentView(
        Long id,
        String fileName,
        String contentType,
        long sizeBytes,
        MessageAttachmentEntity.AttachmentType type,
        String url
) {}
