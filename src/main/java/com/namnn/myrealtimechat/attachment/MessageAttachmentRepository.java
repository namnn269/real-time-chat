package com.namnn.myrealtimechat.attachment;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.time.LocalDateTime;

public interface MessageAttachmentRepository extends JpaRepository<MessageAttachmentEntity, Long> {
    List<MessageAttachmentEntity> findByMessageIdIn(Collection<Long> messageIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select a from MessageAttachmentEntity a
            where a.id in :ids and a.uploaderId = :uploaderId
              and a.messageId is null and a.status = 'READY'
            """)
    List<MessageAttachmentEntity> lockAvailable(
            @Param("ids") Collection<Long> ids,
            @Param("uploaderId") Long uploaderId
    );

    List<MessageAttachmentEntity> findByStatusAndCreatedAtBefore(
            MessageAttachmentEntity.AttachmentStatus status,
            LocalDateTime createdBefore
    );
}
