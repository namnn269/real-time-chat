package com.namnn.myrealtimechat.message;

import com.namnn.myrealtimechat.common.ApiException;
import com.namnn.myrealtimechat.conversation.ConversationParticipantEntity;
import com.namnn.myrealtimechat.conversation.ConversationParticipantRepository;
import com.namnn.myrealtimechat.realtime.RealtimeEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MessageMutationService {
    private static final Set<String> ALLOWED_REACTIONS =
            Set.of("LIKE", "LOVE", "LAUGH", "WOW", "SAD", "CLAP");

    private final MessageRepository messageRepository;
    private final MessageReactionRepository reactionRepository;
    private final ConversationParticipantRepository participantRepository;
    private final MessageAssembler assembler;
    private final MessageEventService eventService;

    @Transactional
    public ChatMessageDto edit(
            Long userId,
            Long conversationId,
            Long messageId,
            EditMessageRequest request
    ) {
        requireMember(conversationId, userId);
        MessageEntity message = requireMessage(conversationId, messageId);
        requireOwner(message, userId);
        if (message.getStatus() == MessageEntity.MessageStatus.DELETED) {
            throw ApiException.badRequest("MESSAGE_DELETED", "Deleted messages cannot be edited");
        }
        if (message.getMessageType() != MessageEntity.MessageType.TEXT) {
            throw ApiException.badRequest(
                    "INVALID_MESSAGE",
                    "Only text messages can be edited"
            );
        }
        LocalDateTime now = LocalDateTime.now();
        message.setContent(request.content().trim());
        message.setStatus(MessageEntity.MessageStatus.UPDATED);
        message.setEditedAt(now);
        message.setUpdatedAt(now);
        ChatMessageDto dto = assembler.toDto(message, userId);
        eventService.enqueue(dto, RealtimeEvent.EventType.MESSAGE_UPDATED, recipients(conversationId));
        return dto;
    }

    @Transactional
    public ChatMessageDto delete(Long userId, Long conversationId, Long messageId) {
        requireMember(conversationId, userId);
        MessageEntity message = requireMessage(conversationId, messageId);
        requireOwner(message, userId);
        if (message.getStatus() != MessageEntity.MessageStatus.DELETED) {
            LocalDateTime now = LocalDateTime.now();
            message.setContent(null);
            message.setStatus(MessageEntity.MessageStatus.DELETED);
            message.setDeletedAt(now);
            message.setUpdatedAt(now);
            reactionRepository.deleteByMessageId(messageId);
        }
        ChatMessageDto dto = assembler.toDto(message, userId);
        eventService.enqueue(dto, RealtimeEvent.EventType.MESSAGE_DELETED, recipients(conversationId));
        return dto;
    }

    @Transactional
    public ChatMessageDto toggleReaction(
            Long userId,
            Long conversationId,
            Long messageId,
            ReactionRequest request
    ) {
        requireMember(conversationId, userId);
        MessageEntity message = requireMessage(conversationId, messageId);
        if (message.getStatus() == MessageEntity.MessageStatus.DELETED) {
            throw ApiException.badRequest("MESSAGE_DELETED", "Deleted messages cannot be reacted to");
        }
        String reaction = request.reaction().trim().toUpperCase();
        if (!ALLOWED_REACTIONS.contains(reaction)) {
            throw ApiException.badRequest("INVALID_REACTION", "Reaction is not supported");
        }
        reactionRepository.findByMessageIdAndUserIdAndReaction(messageId, userId, reaction)
                .ifPresentOrElse(
                        reactionRepository::delete,
                        () -> reactionRepository.save(MessageReactionEntity.builder()
                                .messageId(messageId)
                                .userId(userId)
                                .reaction(reaction)
                                .createdAt(LocalDateTime.now())
                                .build())
                );
        reactionRepository.flush();
        ChatMessageDto dto = assembler.toDto(message, userId);
        eventService.enqueue(dto, RealtimeEvent.EventType.MESSAGE_UPDATED, recipients(conversationId));
        return dto;
    }

    private MessageEntity requireMessage(Long conversationId, Long messageId) {
        MessageEntity message = messageRepository.findById(messageId)
                .orElseThrow(() -> ApiException.notFound("Message not found"));
        if (!message.getConversationId().equals(conversationId)) {
            throw ApiException.notFound("Message not found");
        }
        return message;
    }

    private void requireMember(Long conversationId, Long userId) {
        participantRepository.findByConversationIdAndUserId(conversationId, userId)
                .filter(participant -> participant.getLeftAt() == null)
                .orElseThrow(() -> ApiException.forbidden(
                        "You are not a participant in this conversation"));
    }

    private void requireOwner(MessageEntity message, Long userId) {
        if (!message.getSenderId().equals(userId)) {
            throw ApiException.forbidden("Only the sender can modify this message");
        }
    }

    private Set<Long> recipients(Long conversationId) {
        return participantRepository.findByConversationIdAndLeftAtIsNull(conversationId)
                .stream()
                .map(ConversationParticipantEntity::getUserId)
                .collect(Collectors.toSet());
    }
}
