package com.namnn.myrealtimechat.message;

import com.namnn.myrealtimechat.common.ApiException;
import com.namnn.myrealtimechat.attachment.AttachmentService;
import com.namnn.myrealtimechat.conversation.ConversationEntity;
import com.namnn.myrealtimechat.conversation.ConversationParticipantEntity;
import com.namnn.myrealtimechat.conversation.ConversationParticipantRepository;
import com.namnn.myrealtimechat.conversation.ConversationRepository;
import com.namnn.myrealtimechat.outbox.OutboxService;
import com.namnn.myrealtimechat.notification.NotificationService;
import com.namnn.myrealtimechat.receipt.MessageReceiptRepository;
import com.namnn.myrealtimechat.realtime.MessageRateLimiter;
import com.namnn.myrealtimechat.realtime.RealtimeEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MessageCommandServiceTest {
    @Mock
    MessageRepository messageRepository;
    @Mock
    ConversationRepository conversationRepository;
    @Mock
    ConversationParticipantRepository participantRepository;
    @Mock
    MessageReceiptRepository receiptRepository;
    @Mock
    MessageRateLimiter rateLimiter;
    @Mock
    OutboxService outboxService;
    @Mock
    AttachmentService attachmentService;
    @Mock
    MessageAssembler assembler;
    @Mock
    MessageEventService messageEventService;
    @Mock
    NotificationService notificationService;

    MessageCommandService service;

    @BeforeEach
    void setUp() {
        service = new MessageCommandService(
                messageRepository,
                conversationRepository,
                participantRepository,
                receiptRepository,
                rateLimiter,
                outboxService,
                attachmentService,
                assembler,
                messageEventService,
                notificationService,
                new ObjectMapper()
        );
        lenient().when(attachmentService.claim(anyLong(), anyLong(), any()))
                .thenReturn(List.of());
        lenient().when(assembler.toDto(any(MessageEntity.class), anyLong()))
                .thenAnswer(invocation -> dto(invocation.getArgument(0)));
    }

    @Test
    void sendsMessageUpdatesUnreadAndWritesOutbox() {
        ConversationEntity conversation = conversation();
        ConversationParticipantEntity sender = participant(1L);
        ConversationParticipantEntity recipient = participant(2L);

        when(conversationRepository.findById(20L)).thenReturn(Optional.of(conversation));
        when(participantRepository.lockActiveMembership(20L, 1L)).thenReturn(Optional.of(sender));
        when(messageRepository.findBySenderIdAndClientMessageId(1L, "client-1"))
                .thenReturn(Optional.empty());
        when(messageRepository.saveAndFlush(any(MessageEntity.class))).thenAnswer(invocation -> {
            MessageEntity message = invocation.getArgument(0);
            message.setId(100L);
            return message;
        });
        when(participantRepository.findByConversationIdAndLeftAtIsNull(20L))
                .thenReturn(List.of(sender, recipient));
        ChatMessageDto result = service.create(1L, 20L, request("client-1"));

        assertThat(result.messageId()).isEqualTo(100L);
        assertThat(conversation.getLastMessageId()).isEqualTo(100L);
        verify(participantRepository).incrementUnread(20L, 1L);
        verify(receiptRepository).saveAll(argThat(receipts ->
                ((List<?>) receipts).size() == 1));
        verify(outboxService).enqueue(eq("CONVERSATION"), eq(20L), any());
        verify(messageEventService).enqueue(
                eq(result),
                eq(RealtimeEvent.EventType.MESSAGE_CREATED),
                eq(java.util.Set.of(1L, 2L))
        );
        verify(notificationService).enqueueMessageCreated(result, java.util.Set.of(1L, 2L));
    }

    @Test
    void rejectsNonParticipantBeforeWritingMessage() {
        when(conversationRepository.findById(20L)).thenReturn(Optional.of(conversation()));
        when(participantRepository.lockActiveMembership(20L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(1L, 20L, request("client-1")))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("not a participant");
        verify(messageRepository, never()).saveAndFlush(any());
        verify(outboxService, never()).enqueue(anyString(), anyLong(), any());
    }

    @Test
    void duplicateAcknowledgesSenderWithoutUpdatingUnread() {
        MessageEntity existing = existingMessage(20L, "client-1");
        when(conversationRepository.findById(20L)).thenReturn(Optional.of(conversation()));
        when(participantRepository.lockActiveMembership(20L, 1L))
                .thenReturn(Optional.of(participant(1L)));
        when(messageRepository.findBySenderIdAndClientMessageId(1L, "client-1"))
                .thenReturn(Optional.of(existing));
        ChatMessageDto result = service.create(1L, 20L, request("client-1"));

        assertThat(result.messageId()).isEqualTo(100L);
        verify(messageRepository, never()).saveAndFlush(any());
        verify(participantRepository, never()).incrementUnread(anyLong(), anyLong());
        verify(messageEventService).enqueue(
                eq(result),
                eq(RealtimeEvent.EventType.MESSAGE_CREATED),
                eq(java.util.Set.of(1L))
        );
        verifyNoInteractions(notificationService);
    }

    @Test
    void rejectsClientMessageIdAlreadyUsedInAnotherConversation() {
        MessageEntity existing = existingMessage(99L, "client-1");
        when(conversationRepository.findById(20L)).thenReturn(Optional.of(conversation()));
        when(participantRepository.lockActiveMembership(20L, 1L))
                .thenReturn(Optional.of(participant(1L)));
        when(messageRepository.findBySenderIdAndClientMessageId(1L, "client-1"))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.create(1L, 20L, request("client-1")))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("another conversation");
    }

    private SendChatMessageRequest request(String clientMessageId) {
        return new SendChatMessageRequest(
                clientMessageId,
                MessageEntity.MessageType.TEXT,
                "hello",
                null,
                List.of()
        );
    }

    private ConversationEntity conversation() {
        return ConversationEntity.builder()
                .id(20L)
                .type(ConversationEntity.ConversationType.DIRECT)
                .createdBy(1L)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    private ConversationParticipantEntity participant(Long userId) {
        return ConversationParticipantEntity.builder()
                .id(userId)
                .conversationId(20L)
                .userId(userId)
                .role(ConversationParticipantEntity.ParticipantRole.MEMBER)
                .joinedAt(LocalDateTime.now())
                .build();
    }

    private MessageEntity existingMessage(Long conversationId, String clientMessageId) {
        LocalDateTime now = LocalDateTime.now();
        return MessageEntity.builder()
                .id(100L)
                .conversationId(conversationId)
                .senderId(1L)
                .clientMessageId(clientMessageId)
                .messageType(MessageEntity.MessageType.TEXT)
                .content("hello")
                .status(MessageEntity.MessageStatus.SENT)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    private ChatMessageDto dto(MessageEntity message) {
        return new ChatMessageDto(
                message.getId(),
                message.getClientMessageId(),
                message.getConversationId(),
                message.getSenderId(),
                null,
                message.getMessageType(),
                message.getContent(),
                message.getStatus().name(),
                "SENT",
                message.getReplyToMessageId(),
                List.of(),
                List.of(),
                message.getCreatedAt().toInstant(java.time.ZoneOffset.UTC),
                message.getUpdatedAt().toInstant(java.time.ZoneOffset.UTC),
                null,
                null
        );
    }
}
