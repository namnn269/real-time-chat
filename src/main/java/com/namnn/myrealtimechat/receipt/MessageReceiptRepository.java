package com.namnn.myrealtimechat.receipt;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface MessageReceiptRepository extends JpaRepository<MessageReceiptEntity, Long> {
    @Modifying
    @Query("""
            update MessageReceiptEntity r
            set r.status = com.namnn.myrealtimechat.receipt.MessageReceiptEntity.ReceiptStatus.READ,
                r.readAt = :readAt
            where r.userId = :userId and r.messageId <= :messageId
            and r.messageId in (select m.id from MessageEntity m where m.conversationId = :conversationId)
            """)
    int markRead(@Param("conversationId") Long conversationId,
                 @Param("userId") Long userId,
                 @Param("messageId") Long messageId,
                 @Param("readAt") LocalDateTime readAt);
}
