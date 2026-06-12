package com.namnn.myrealtimechat.notification;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface NotificationOutboxRepository
        extends JpaRepository<NotificationOutboxEntity, Long> {
    @Query(value = """
            SELECT * FROM notification_outbox
            WHERE status = 'NEW' AND next_attempt_at <= UTC_TIMESTAMP(6)
            ORDER BY id
            LIMIT :limit
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<NotificationOutboxEntity> lockNextBatch(@Param("limit") int limit);
}
