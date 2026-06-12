package com.namnn.myrealtimechat.message;

import com.namnn.myrealtimechat.attachment.AttachmentService;
import com.namnn.myrealtimechat.attachment.MessageAttachmentEntity;
import com.namnn.myrealtimechat.common.ApiException;
import com.namnn.myrealtimechat.conversation.ConversationEntity;
import com.namnn.myrealtimechat.conversation.ConversationParticipantEntity;
import com.namnn.myrealtimechat.conversation.ConversationParticipantRepository;
import com.namnn.myrealtimechat.conversation.ConversationRepository;
import com.namnn.myrealtimechat.outbox.OutboxService;
import com.namnn.myrealtimechat.notification.NotificationService;
import com.namnn.myrealtimechat.receipt.MessageReceiptEntity;
import com.namnn.myrealtimechat.receipt.MessageReceiptRepository;
import com.namnn.myrealtimechat.realtime.MessageRateLimiter;
import com.namnn.myrealtimechat.realtime.RealtimeEvent;
import com.namnn.myrealtimechat.realtime.RedisChatEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MessageCommandService {
    private final MessageRepository messageRepository;
    private final ConversationRepository conversationRepository;
    private final ConversationParticipantRepository participantRepository;
    private final MessageReceiptRepository receiptRepository;
    private final MessageRateLimiter rateLimiter;
    private final OutboxService outboxService;
    private final AttachmentService attachmentService;
    private final MessageAssembler assembler;
    private final MessageEventService messageEventService;
    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public ChatMessageDto create(Long senderId, Long conversationId, SendChatMessageRequest request) {
        ConversationEntity conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> ApiException.notFound("Conversation not found"));
        participantRepository.lockActiveMembership(conversationId, senderId)
                .orElseThrow(() -> ApiException.forbidden("You are not a participant in this conversation"));

        Optional<MessageEntity> existing =
                messageRepository.findBySenderIdAndClientMessageId(senderId, request.clientMessageId());
        if (existing.isPresent()) {
            return acknowledgeDuplicate(existing.get(), conversationId, senderId);
        }

        validateRequest(conversationId, request);
        rateLimiter.check(senderId);

        LocalDateTime now = LocalDateTime.now();
        MessageEntity message = messageRepository.saveAndFlush(MessageEntity.builder()
                .conversationId(conversationId)
                .senderId(senderId)
                .clientMessageId(request.clientMessageId())
                .messageType(request.messageType())
                .content(trimToNull(request.content()))
                .status(MessageEntity.MessageStatus.SENT)
                .replyToMessageId(request.replyToMessageId())
                .createdAt(now)
                .updatedAt(now)
                .build());
        List<MessageAttachmentEntity> attachments = attachmentService.claim(
                senderId,
                message.getId(),
                request.attachmentIds()
        );
        validateAttachmentTypes(request.messageType(), attachments);

        conversation.setLastMessageId(message.getId());
        conversation.setUpdatedAt(now);
        participantRepository.incrementUnread(conversationId, senderId);

        List<ConversationParticipantEntity> participants =
                participantRepository.findByConversationIdAndLeftAtIsNull(conversationId);
        receiptRepository.saveAll(participants.stream()
                .filter(participant -> !participant.getUserId().equals(senderId))
                .map(participant -> MessageReceiptEntity.builder()
                        .messageId(message.getId())
                        .userId(participant.getUserId())
                        .status(MessageReceiptEntity.ReceiptStatus.SENT)
                        .build())
                .toList());

        Set<Long> recipients = participants.stream()
                .map(ConversationParticipantEntity::getUserId)
                .collect(Collectors.toSet());
        ChatMessageDto dto = assembler.toDto(message, senderId);
        messageEventService.enqueue(
                dto,
                RealtimeEvent.EventType.MESSAGE_CREATED,
                recipients
        );
        notificationService.enqueueMessageCreated(dto, recipients);
        RealtimeEvent<?> conversationEvent = RealtimeEvent.create(
                RealtimeEvent.EventType.CONVERSATION_UPDATED,
                Map.of(
                        "conversationId", conversationId,
                        "lastMessage", dto,
                        "updatedAt", now.toInstant(ZoneOffset.UTC)
                )
        );
        outboxService.enqueue("CONVERSATION", conversationId,
                new RedisChatEvent(
                        recipients,
                        "/queue/conversations",
                        jsonEvent(conversationEvent)
                ));
        return dto;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<ChatMessageDto> recoverDuplicate(
            Long senderId,
            Long conversationId,
            String clientMessageId
    ) {
        return messageRepository.findBySenderIdAndClientMessageId(senderId, clientMessageId)
                .map(message -> acknowledgeDuplicate(message, conversationId, senderId));
    }

    private ChatMessageDto acknowledgeDuplicate(MessageEntity message, Long conversationId, Long senderId) {
        if (!message.getConversationId().equals(conversationId)) {
            throw ApiException.badRequest("INVALID_MESSAGE",
                    "clientMessageId is already used by another conversation");
        }
        ChatMessageDto dto = assembler.toDto(message, senderId);
        messageEventService.enqueue(
                dto,
                RealtimeEvent.EventType.MESSAGE_CREATED,
                Set.of(senderId)
        );
        return dto;
    }

    private RealtimeEvent<tools.jackson.databind.JsonNode> jsonEvent(RealtimeEvent<?> event) {
        return new RealtimeEvent<>(
                event.eventId(),
                event.eventType(),
                event.occurredAt(),
                objectMapper.valueToTree(event.data())
        );
    }

    private void validateRequest(Long conversationId, SendChatMessageRequest request) {
        if (request.messageType() == MessageEntity.MessageType.SYSTEM) {
            throw ApiException.badRequest("INVALID_MESSAGE", "SYSTEM messages are server generated");
        }
        boolean hasContent = request.content() != null && !request.content().isBlank();
        boolean hasAttachments = request.attachmentIds() != null && !request.attachmentIds().isEmpty();
        if (request.messageType() == MessageEntity.MessageType.TEXT && !hasContent) {
            throw ApiException.badRequest("INVALID_MESSAGE", "Text content is required");
        }
        if (request.messageType() != MessageEntity.MessageType.TEXT && !hasAttachments) {
            throw ApiException.badRequest("INVALID_MESSAGE", "Attachment is required");
        }
        if (request.replyToMessageId() == null) {
            return;
        }
        MessageEntity reply = messageRepository.findById(request.replyToMessageId())
                .orElseThrow(() -> ApiException.badRequest("INVALID_MESSAGE", "Reply message does not exist"));
        if (!reply.getConversationId().equals(conversationId)) {
            throw ApiException.badRequest("INVALID_MESSAGE",
                    "Reply message belongs to another conversation");
        }
    }

    private void validateAttachmentTypes(
            MessageEntity.MessageType messageType,
            List<MessageAttachmentEntity> attachments
    ) {
        if (messageType == MessageEntity.MessageType.IMAGE
                && attachments.stream().anyMatch(attachment ->
                attachment.getAttachmentType() != MessageAttachmentEntity.AttachmentType.IMAGE)) {
            throw ApiException.badRequest(
                    "INVALID_ATTACHMENT",
                    "IMAGE messages can contain only image attachments"
            );
        }
    }

    private String trimToNull(String content) {
        if (content == null || content.isBlank()) {
            return null;
        }
        return content.trim();
    }
}
