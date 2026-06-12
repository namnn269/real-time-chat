package com.namnn.myrealtimechat.receipt;

import tools.jackson.databind.ObjectMapper;
import com.namnn.myrealtimechat.common.ApiException;
import com.namnn.myrealtimechat.conversation.ConversationParticipantEntity;
import com.namnn.myrealtimechat.conversation.ConversationParticipantRepository;
import com.namnn.myrealtimechat.message.MessageEntity;
import com.namnn.myrealtimechat.message.MessageRepository;
import com.namnn.myrealtimechat.outbox.OutboxService;
import com.namnn.myrealtimechat.realtime.RealtimeEvent;
import com.namnn.myrealtimechat.realtime.RedisChatEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReceiptService {
    private final ConversationParticipantRepository participantRepository;
    private final MessageRepository messageRepository;
    private final MessageReceiptRepository receiptRepository;
    private final OutboxService outboxService;
    private final ObjectMapper objectMapper;

    @Transactional
    public ReadResult markRead(Long userId, Long conversationId, MarkReadRequest request) {
        ConversationParticipantEntity membership = participantRepository
                .findByConversationIdAndUserId(conversationId, userId)
                .filter(participant -> participant.getLeftAt() == null)
                .orElseThrow(() -> ApiException.forbidden("You are not a participant in this conversation"));
        MessageEntity message = messageRepository.findById(request.lastReadMessageId())
                .orElseThrow(() -> ApiException.badRequest("INVALID_READ_CURSOR", "Message does not exist"));
        if (!message.getConversationId().equals(conversationId)) {
            throw ApiException.badRequest("INVALID_READ_CURSOR", "Message belongs to another conversation");
        }
        if (membership.getLastReadMessageId() != null
                && membership.getLastReadMessageId() >= request.lastReadMessageId()) {
            return new ReadResult(conversationId, userId, membership.getLastReadMessageId());
        }

        LocalDateTime now = LocalDateTime.now();
        participantRepository.markRead(conversationId, userId, request.lastReadMessageId());
        receiptRepository.markRead(conversationId, userId, request.lastReadMessageId(), now);
        Set<Long> recipients = participantRepository.findByConversationIdAndLeftAtIsNull(conversationId).stream()
                .map(ConversationParticipantEntity::getUserId)
                .collect(Collectors.toSet());
        ReadResult result = new ReadResult(conversationId, userId, request.lastReadMessageId());
        RealtimeEvent<tools.jackson.databind.JsonNode> event = RealtimeEvent.create(
                RealtimeEvent.EventType.READ_RECEIPT,
                objectMapper.valueToTree(Map.of(
                        "conversationId", conversationId,
                        "userId", userId,
                        "lastReadMessageId", request.lastReadMessageId(),
                        "readAt", now.toInstant(ZoneOffset.UTC)
                )));
        outboxService.enqueue("CONVERSATION", conversationId,
                new RedisChatEvent(recipients, "/queue/messages", event));
        return result;
    }

    public record ReadResult(Long conversationId, Long userId, Long lastReadMessageId) {}
}
