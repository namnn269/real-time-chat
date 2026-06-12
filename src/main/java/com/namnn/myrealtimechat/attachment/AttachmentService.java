package com.namnn.myrealtimechat.attachment;

import com.namnn.myrealtimechat.common.ApiException;
import com.namnn.myrealtimechat.config.ChatProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AttachmentService {
    private static final Set<String> BLOCKED_CONTENT_TYPES = Set.of(
            "application/x-msdownload",
            "application/x-sh",
            "application/x-executable",
            "text/html",
            "application/javascript"
    );

    private final MessageAttachmentRepository repository;
    private final AttachmentStorageService storageService;
    private final ChatProperties properties;

    @Transactional
    public AttachmentView upload(Long uploaderId, MultipartFile file) {
        validate(file);
        String contentType = Objects.requireNonNullElse(
                file.getContentType(),
                "application/octet-stream"
        ).toLowerCase(Locale.ROOT);
        String filename = safeFilename(file.getOriginalFilename());
        String objectKey = uploaderId + "/" + UUID.randomUUID() + "/" + filename;
        try {
            storageService.put(objectKey, file.getInputStream(), file.getSize(), contentType);
        } catch (IOException exception) {
            throw ApiException.badRequest("INVALID_ATTACHMENT", "Could not read uploaded file");
        }

        try {
            MessageAttachmentEntity attachment = repository.saveAndFlush(
                    MessageAttachmentEntity.builder()
                            .uploaderId(uploaderId)
                            .objectKey(objectKey)
                            .originalFilename(filename)
                            .contentType(contentType)
                            .sizeBytes(file.getSize())
                            .attachmentType(contentType.startsWith("image/")
                                    ? MessageAttachmentEntity.AttachmentType.IMAGE
                                    : MessageAttachmentEntity.AttachmentType.FILE)
                            .status(MessageAttachmentEntity.AttachmentStatus.READY)
                            .createdAt(LocalDateTime.now())
                            .build()
            );
            return toView(attachment);
        } catch (RuntimeException exception) {
            storageService.remove(objectKey);
            throw exception;
        }
    }

    @Transactional
    public List<MessageAttachmentEntity> claim(
            Long uploaderId,
            Long messageId,
            Collection<Long> attachmentIds
    ) {
        if (attachmentIds == null || attachmentIds.isEmpty()) {
            return List.of();
        }
        Set<Long> uniqueIds = new LinkedHashSet<>(attachmentIds);
        List<MessageAttachmentEntity> attachments =
                repository.lockAvailable(uniqueIds, uploaderId);
        if (attachments.size() != uniqueIds.size()) {
            throw ApiException.badRequest(
                    "INVALID_ATTACHMENT",
                    "One or more attachments are unavailable"
            );
        }
        attachments.forEach(attachment -> {
            attachment.setMessageId(messageId);
            attachment.setStatus(MessageAttachmentEntity.AttachmentStatus.ATTACHED);
        });
        return attachments;
    }

    @Transactional(readOnly = true)
    public Map<Long, List<AttachmentView>> viewsByMessage(Collection<Long> messageIds) {
        if (messageIds.isEmpty()) {
            return Map.of();
        }
        return repository.findByMessageIdIn(messageIds).stream()
                .collect(Collectors.groupingBy(
                        MessageAttachmentEntity::getMessageId,
                        Collectors.mapping(this::toView, Collectors.toList())
                ));
    }

    public List<AttachmentView> views(Collection<MessageAttachmentEntity> attachments) {
        return attachments.stream().map(this::toView).toList();
    }

    private AttachmentView toView(MessageAttachmentEntity attachment) {
        return new AttachmentView(
                attachment.getId(),
                attachment.getOriginalFilename(),
                attachment.getContentType(),
                attachment.getSizeBytes(),
                attachment.getAttachmentType(),
                storageService.presignedGet(attachment.getObjectKey())
        );
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("INVALID_ATTACHMENT", "Attachment is empty");
        }
        if (file.getSize() > properties.storage().maxFileSizeBytes()) {
            throw ApiException.badRequest("ATTACHMENT_TOO_LARGE", "Attachment exceeds size limit");
        }
        String contentType = Objects.requireNonNullElse(file.getContentType(), "")
                .toLowerCase(Locale.ROOT);
        if (BLOCKED_CONTENT_TYPES.contains(contentType)) {
            throw ApiException.badRequest("INVALID_ATTACHMENT", "Attachment type is not allowed");
        }
    }

    private String safeFilename(String originalFilename) {
        String value = Objects.requireNonNullElse(originalFilename, "attachment");
        value = value.replace('\\', '/');
        value = value.substring(value.lastIndexOf('/') + 1)
                .replaceAll("[^A-Za-z0-9._ -]", "_")
                .trim();
        return value.isBlank() ? "attachment" : value.substring(0, Math.min(value.length(), 255));
    }
}
