package com.namnn.myrealtimechat.message;

import com.namnn.myrealtimechat.conversation.ConversationParticipantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MessageServiceTest {
    @Mock
    MessageCommandService commandService;
    @Mock
    MessageRepository messageRepository;
    @Mock
    ConversationParticipantRepository participantRepository;
    @Mock
    MessageAssembler assembler;

    MessageService service;

    @BeforeEach
    void setUp() {
        service = new MessageService(
                commandService,
                messageRepository,
                participantRepository,
                assembler
        );
    }

    @Test
    void sendsMessageThroughTransactionalCommand() {
        SendChatMessageRequest request = request("client-1");
        ChatMessageDto expected = message(10L, "client-1");
        when(commandService.create(1L, 2L, request)).thenReturn(expected);

        assertThat(service.send(1L, 2L, request)).isEqualTo(expected);
        verify(commandService, never()).recoverDuplicate(anyLong(), anyLong(), anyString());
    }

    @Test
    void recoversDuplicateAfterUniqueConstraintRace() {
        SendChatMessageRequest request = request("client-1");
        ChatMessageDto expected = message(10L, "client-1");
        DataIntegrityViolationException conflict = new DataIntegrityViolationException("duplicate");
        when(commandService.create(1L, 2L, request)).thenThrow(conflict);
        when(commandService.recoverDuplicate(1L, 2L, "client-1"))
                .thenReturn(Optional.of(expected));

        assertThat(service.send(1L, 2L, request)).isEqualTo(expected);
    }

    @Test
    void rethrowsConstraintFailureWhenNoDuplicateExists() {
        SendChatMessageRequest request = request("client-1");
        DataIntegrityViolationException conflict = new DataIntegrityViolationException("other constraint");
        when(commandService.create(1L, 2L, request)).thenThrow(conflict);
        when(commandService.recoverDuplicate(1L, 2L, "client-1"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.send(1L, 2L, request)).isSameAs(conflict);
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

    private ChatMessageDto message(Long messageId, String clientMessageId) {
        Instant now = Instant.now();
        return new ChatMessageDto(
                messageId,
                clientMessageId,
                2L,
                1L,
                null,
                MessageEntity.MessageType.TEXT,
                "hello",
                "SENT",
                "SENT",
                null,
                List.of(),
                List.of(),
                now,
                now,
                null,
                null
        );
    }
}
