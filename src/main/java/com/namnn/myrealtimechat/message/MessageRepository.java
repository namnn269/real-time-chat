package com.namnn.myrealtimechat.message;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MessageRepository extends JpaRepository<MessageEntity, Long> {
    Optional<MessageEntity> findBySenderIdAndClientMessageId(Long senderId, String clientMessageId);
    List<MessageEntity> findByConversationIdOrderByIdDesc(Long conversationId, Pageable pageable);
    List<MessageEntity> findByConversationIdAndIdLessThanOrderByIdDesc(Long conversationId, Long id, Pageable pageable);
    List<MessageEntity> findByConversationIdAndIdGreaterThanOrderByIdAsc(Long conversationId, Long id, Pageable pageable);
}
