package com.namnn.myrealtimechat.message;

import com.namnn.myrealtimechat.conversation.ConversationParticipantEntity;
import com.namnn.myrealtimechat.conversation.ConversationParticipantRepository;
import com.namnn.myrealtimechat.realtime.RealtimeEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MessageMutationServiceTest {
    @Mock
    MessageRepository messageRepository;
    @Mock
    MessageReactionRepository reactionRepository;
    @Mock
    ConversationParticipantRepository participantRepository;
    @Mock
    MessageAssembler assembler;
    @Mock
    MessageEventService eventService;

    MessageMutationService service;
    MessageEntity message;

    @BeforeEach
    void setUp() {
        service = new MessageMutationService(
                messageRepository,
                reactionRepository,
                participantRepository,
                assembler,
                eventService
        );
        message = MessageEntity.builder()
                .id(100L)
                .conversationId(20L)
                .senderId(1L)
                .messageType(MessageEntity.MessageType.TEXT)
                .content("before")
                .status(MessageEntity.MessageStatus.SENT)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        lenient().when(participantRepository.findByConversationIdAndUserId(20L, 1L))
                .thenReturn(Optional.of(participant(1L)));
        lenient().when(participantRepository.findByConversationIdAndLeftAtIsNull(20L))
                .thenReturn(List.of(participant(1L), participant(2L)));
        lenient().when(messageRepository.findById(100L)).thenReturn(Optional.of(message));
        lenient().when(assembler.toDto(message, 1L)).thenAnswer(invocation -> dto());
    }

    @Test
    void editsOwnedTextMessageAndPublishesDurableEvent() {
        ChatMessageDto result =
                service.edit(1L, 20L, 100L, new EditMessageRequest("after"));

        assertThat(message.getContent()).isEqualTo("after");
        assertThat(message.getEditedAt()).isNotNull();
        verify(eventService).enqueue(
                result,
                RealtimeEvent.EventType.MESSAGE_UPDATED,
                Set.of(1L, 2L)
        );
    }

    @Test
    void deletesOwnedMessageAndClearsReactions() {
        ChatMessageDto result = service.delete(1L, 20L, 100L);

        assertThat(message.getStatus()).isEqualTo(MessageEntity.MessageStatus.DELETED);
        assertThat(message.getContent()).isNull();
        verify(reactionRepository).deleteByMessageId(100L);
        verify(eventService).enqueue(
                result,
                RealtimeEvent.EventType.MESSAGE_DELETED,
                Set.of(1L, 2L)
        );
    }

    @Test
    void rejectsEditingAnotherUsersMessage() {
        message.setSenderId(2L);

        assertThatThrownBy(() ->
                service.edit(1L, 20L, 100L, new EditMessageRequest("after")))
                .hasMessageContaining("Only the sender");
    }

    @Test
    void togglesSupportedReaction() {
        service.toggleReaction(1L, 20L, 100L, new ReactionRequest("like"));

        verify(reactionRepository).save(argThat(reaction ->
                reaction.getReaction().equals("LIKE")
                        && reaction.getMessageId().equals(100L)));
        verify(reactionRepository).flush();
    }

    private ConversationParticipantEntity participant(Long userId) {
        return ConversationParticipantEntity.builder()
                .conversationId(20L)
                .userId(userId)
                .joinedAt(LocalDateTime.now())
                .build();
    }

    private ChatMessageDto dto() {
        Instant now = Instant.now();
        return new ChatMessageDto(
                100L, "client", 20L, message.getSenderId(), null,
                message.getMessageType(), message.getContent(), message.getStatus().name(),
                "SENT", null, List.of(), List.of(), now, now,
                message.getEditedAt() == null ? null : now,
                message.getDeletedAt() == null ? null : now
        );
    }
}
