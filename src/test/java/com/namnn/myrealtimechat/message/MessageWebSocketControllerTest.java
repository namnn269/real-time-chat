package com.namnn.myrealtimechat.message;

import com.namnn.myrealtimechat.common.ApiException;
import com.namnn.myrealtimechat.conversation.ConversationParticipantEntity;
import com.namnn.myrealtimechat.conversation.ConversationParticipantRepository;
import com.namnn.myrealtimechat.receipt.MarkReadRequest;
import com.namnn.myrealtimechat.receipt.ReceiptService;
import com.namnn.myrealtimechat.realtime.RedisChatEvent;
import com.namnn.myrealtimechat.realtime.RedisChatPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MessageWebSocketControllerTest {
    @Mock
    MessageService messageService;
    @Mock
    ReceiptService receiptService;
    @Mock
    ConversationParticipantRepository participantRepository;
    @Mock
    RedisChatPublisher publisher;

    MessageWebSocketController controller;

    @BeforeEach
    void setUp() {
        controller = new MessageWebSocketController(
                messageService,
                receiptService,
                participantRepository,
                publisher,
                new ObjectMapper()
        );
    }

    @Test
    void delegatesMessageUsingAuthenticatedPrincipal() {
        SendChatMessageRequest request = new SendChatMessageRequest(
                "client-1",
                MessageEntity.MessageType.TEXT,
                "hello",
                null,
                java.util.List.of()
        );
        Principal principal = () -> "42";

        controller.send(20L, request, principal);

        verify(messageService).send(42L, 20L, request);
    }

    @Test
    void delegatesReadUsingAuthenticatedPrincipal() {
        MarkReadRequest request = new MarkReadRequest(100L);

        controller.read(20L, request, () -> "42");

        verify(receiptService).markRead(42L, 20L, request);
    }

    @Test
    void publishesTypingToOtherConversationParticipants() {
        ConversationParticipantEntity sender = participant(42L);
        ConversationParticipantEntity recipient = participant(7L);
        when(participantRepository.findByConversationIdAndUserId(20L, 42L))
                .thenReturn(Optional.of(sender));
        when(participantRepository.findByConversationIdAndLeftAtIsNull(20L))
                .thenReturn(List.of(sender, recipient));

        controller.typing(20L, new TypingRequest(true), () -> "42");

        var eventCaptor = org.mockito.ArgumentCaptor.forClass(RedisChatEvent.class);
        verify(publisher).publish(eventCaptor.capture());
        assertThat(eventCaptor.getValue().recipientIds()).containsExactly(7L);
        assertThat(eventCaptor.getValue().destination()).isEqualTo("/queue/messages");
        assertThat(eventCaptor.getValue().event().eventType()).isEqualTo(
                com.namnn.myrealtimechat.realtime.RealtimeEvent.EventType.TYPING);
    }

    @Test
    void businessErrorContainsConversationAndClientMessageContext() {
        Message<byte[]> source = message(
                "/app/conversations/20/messages",
                """
                {"clientMessageId":"client-1","messageType":"TEXT","content":"hello"}
                """
        );

        var event = controller.apiError(
                ApiException.forbidden("User is not a participant of this conversation"),
                source
        );

        assertThat(event.eventType()).isEqualTo(
                com.namnn.myrealtimechat.realtime.RealtimeEvent.EventType.ERROR);
        assertThat(event.data().code()).isEqualTo("CONVERSATION_ACCESS_DENIED");
        assertThat(event.data().conversationId()).isEqualTo(20L);
        assertThat(event.data().clientMessageId()).isEqualTo("client-1");
    }

    @Test
    void unexpectedErrorDoesNotExposeExceptionMessage() {
        Message<byte[]> source = message(
                "/app/conversations/20/messages",
                """
                {"clientMessageId":"client-1"}
                """
        );

        var event = controller.unexpectedError(
                new IllegalStateException("database password leaked"),
                source
        );

        assertThat(event.data().code()).isEqualTo("INTERNAL_ERROR");
        assertThat(event.data().message()).isEqualTo("An unexpected error occurred");
    }

    private Message<byte[]> message(String destination, String payload) {
        SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.create();
        accessor.setDestination(destination);
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(
                payload.getBytes(StandardCharsets.UTF_8),
                accessor.getMessageHeaders()
        );
    }

    private ConversationParticipantEntity participant(Long userId) {
        return ConversationParticipantEntity.builder()
                .conversationId(20L)
                .userId(userId)
                .role(ConversationParticipantEntity.ParticipantRole.MEMBER)
                .build();
    }
}
