package com.namnn.myrealtimechat.message;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MessageReactionRepository extends JpaRepository<MessageReactionEntity, Long> {
    List<MessageReactionEntity> findByMessageIdIn(Collection<Long> messageIds);

    Optional<MessageReactionEntity> findByMessageIdAndUserIdAndReaction(
            Long messageId,
            Long userId,
            String reaction
    );

    void deleteByMessageId(Long messageId);
}
