package com.namnn.myrealtimechat.attachment;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class AttachmentCleanupJob {
    private final MessageAttachmentRepository repository;
    private final AttachmentStorageService storageService;

    @Scheduled(fixedDelayString = "${chat.storage.cleanup-interval-ms:3600000}")
    @Transactional
    public void removeOrphanedUploads() {
        repository.findByStatusAndCreatedAtBefore(
                        MessageAttachmentEntity.AttachmentStatus.READY,
                        LocalDateTime.now().minusHours(24)
                )
                .forEach(attachment -> {
                    storageService.remove(attachment.getObjectKey());
                    repository.delete(attachment);
                });
    }
}
