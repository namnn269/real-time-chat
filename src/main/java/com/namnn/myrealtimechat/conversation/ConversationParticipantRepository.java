package com.namnn.myrealtimechat.conversation;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ConversationParticipantRepository extends JpaRepository<ConversationParticipantEntity, Long> {
    Optional<ConversationParticipantEntity> findByConversationIdAndUserId(Long conversationId, Long userId);
    List<ConversationParticipantEntity> findByConversationIdAndLeftAtIsNull(Long conversationId);
    List<ConversationParticipantEntity> findByConversationIdInAndLeftAtIsNull(Collection<Long> conversationIds);

    @Query("""
            select distinct peer.userId from ConversationParticipantEntity peer
            where peer.leftAt is null and peer.conversationId in (
                select mine.conversationId from ConversationParticipantEntity mine
                where mine.userId = :userId and mine.leftAt is null
            )
            """)
    List<Long> findPresenceAudience(@Param("userId") Long userId);

    @Query("""
            select p from ConversationParticipantEntity p
            where p.userId = :userId and p.leftAt is null
            order by p.conversationId
            """)
    List<ConversationParticipantEntity> findActiveByUserId(@Param("userId") Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select p from ConversationParticipantEntity p
            where p.conversationId = :conversationId and p.userId = :userId and p.leftAt is null
            """)
    Optional<ConversationParticipantEntity> lockActiveMembership(
            @Param("conversationId") Long conversationId,
            @Param("userId") Long userId
    );

    @Modifying
    @Query("""
            update ConversationParticipantEntity p
            set p.unreadCount = p.unreadCount + 1
            where p.conversationId = :conversationId and p.userId <> :senderId and p.leftAt is null
            """)
    int incrementUnread(@Param("conversationId") Long conversationId, @Param("senderId") Long senderId);

    @Modifying
    @Query("""
            update ConversationParticipantEntity p
            set p.lastReadMessageId = :messageId, p.unreadCount = 0
            where p.conversationId = :conversationId and p.userId = :userId and p.leftAt is null
            """)
    int markRead(@Param("conversationId") Long conversationId,
                 @Param("userId") Long userId,
                 @Param("messageId") Long messageId);

    @Modifying
    @Query("""
            update ConversationParticipantEntity p
            set p.leftAt = :leftAt
            where p.conversationId = :conversationId and p.userId = :userId and p.leftAt is null
            """)
    int leave(@Param("conversationId") Long conversationId,
              @Param("userId") Long userId,
              @Param("leftAt") LocalDateTime leftAt);
}
