package com.namnn.myrealtimechat;

import com.namnn.myrealtimechat.auth.AuthService;
import com.namnn.myrealtimechat.attachment.AttachmentService;
import com.namnn.myrealtimechat.common.ApiException;
import com.namnn.myrealtimechat.conversation.ConversationService;
import com.namnn.myrealtimechat.message.MessageEntity;
import com.namnn.myrealtimechat.message.MessageMutationService;
import com.namnn.myrealtimechat.message.EditMessageRequest;
import com.namnn.myrealtimechat.message.ReactionRequest;
import com.namnn.myrealtimechat.message.MessageRepository;
import com.namnn.myrealtimechat.message.MessageService;
import com.namnn.myrealtimechat.message.SendChatMessageRequest;
import com.namnn.myrealtimechat.outbox.OutboxEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChatIntegrationTests extends AbstractIntegrationTest {
    @Autowired
    AuthService authService;

    @Autowired
    ConversationService conversationService;

    @Autowired
    MessageService messageService;

    @Autowired
    MessageMutationService messageMutationService;

    @Autowired
    AttachmentService attachmentService;

    @Autowired
    MessageRepository messageRepository;

    @Autowired
    OutboxEventRepository outboxEventRepository;

    @Test
    void registerAndLoginReturnAuthenticatedUser() {
        String username = unique("auth");
        AuthService.AuthResponse registered = authService.register(
                authRequest(username), deviceInfo());
        AuthService.AuthResponse loggedIn = authService.login(
                authRequest(username), deviceInfo());

        assertThat(registered.accessToken()).isNotBlank();
        assertThat(loggedIn.user().id()).isEqualTo(registered.user().id());
        assertThat(loggedIn.user().username()).isEqualTo(username);
    }

    @Test
    void directConversationCreationIsIdempotent() {
        AuthService.AuthResponse alice = user("alice");
        AuthService.AuthResponse bob = user("bob");

        var first = conversationService.createDirect(
                alice.user().id(),
                new ConversationService.DirectConversationRequest(bob.user().username()));
        var second = conversationService.createDirect(
                alice.user().id(),
                new ConversationService.DirectConversationRequest(bob.user().username()));

        assertThat(second.id()).isEqualTo(first.id());
        assertThat(first.participants()).hasSize(2);
    }

    @Test
    void refreshTokenRotatesAndOldTokenCannotBeReused() {
        AuthService.AuthResponse initial = user("refresh");

        AuthService.AuthResponse refreshed = authService.refresh(
                new AuthService.RefreshRequest(initial.refreshToken(), "rotated-device"),
                deviceInfo()
        );

        assertThat(refreshed.refreshToken()).isNotEqualTo(initial.refreshToken());
        assertThatThrownBy(() -> authService.refresh(
                new AuthService.RefreshRequest(initial.refreshToken(), "replay"),
                deviceInfo()
        )).isInstanceOf(ApiException.class)
                .extracting("code")
                .isEqualTo("INVALID_REFRESH_TOKEN");
    }

    @Test
    void messageCanBeEditedReactedToDeletedAndSentWithAttachment() {
        AuthService.AuthResponse alice = user("phase3alice");
        AuthService.AuthResponse bob = user("phase3bob");
        Long conversationId = conversationService.createDirect(
                alice.user().id(),
                new ConversationService.DirectConversationRequest(bob.user().username())
        ).id();
        var text = messageService.send(
                alice.user().id(),
                conversationId,
                request(UUID.randomUUID().toString(), "before")
        );

        var edited = messageMutationService.edit(
                alice.user().id(),
                conversationId,
                text.messageId(),
                new EditMessageRequest("after")
        );
        var reacted = messageMutationService.toggleReaction(
                bob.user().id(),
                conversationId,
                text.messageId(),
                new ReactionRequest("LIKE")
        );
        var deleted = messageMutationService.delete(
                alice.user().id(),
                conversationId,
                text.messageId()
        );

        assertThat(edited.content()).isEqualTo("after");
        assertThat(reacted.reactions()).extracting("reaction").contains("LIKE");
        assertThat(deleted.status()).isEqualTo("DELETED");

        var attachment = attachmentService.upload(
                alice.user().id(),
                new MockMultipartFile(
                        "file",
                        "photo.png",
                        "image/png",
                        new byte[]{1, 2, 3}
                )
        );
        var image = messageService.send(
                alice.user().id(),
                conversationId,
                new SendChatMessageRequest(
                        UUID.randomUUID().toString(),
                        MessageEntity.MessageType.IMAGE,
                        "",
                        null,
                        java.util.List.of(attachment.id())
                )
        );

        assertThat(image.attachments()).hasSize(1);
        assertThat(image.attachments().getFirst().fileName()).isEqualTo("photo.png");
    }

    @Test
    void messagesAreIdempotentAndUseKeysetPagination() {
        AuthService.AuthResponse alice = user("sender");
        AuthService.AuthResponse bob = user("receiver");
        AuthService.AuthResponse outsider = user("outsider");
        Long conversationId = conversationService.createDirect(
                alice.user().id(),
                new ConversationService.DirectConversationRequest(bob.user().username())).id();

        String clientId = UUID.randomUUID().toString();
        long messagesBefore = messageRepository.count();
        long outboxBefore = outboxEventRepository.count();
        var first = messageService.send(alice.user().id(), conversationId,
                request(clientId, "one"));
        long outboxAfterFirstSend = outboxEventRepository.count();
        var duplicate = messageService.send(alice.user().id(), conversationId,
                request(clientId, "one"));
        long outboxAfterDuplicate = outboxEventRepository.count();
        var second = messageService.send(alice.user().id(), conversationId,
                request(UUID.randomUUID().toString(), "two"));
        var third = messageService.send(alice.user().id(), conversationId,
                request(UUID.randomUUID().toString(), "three"));

        assertThat(duplicate.messageId()).isEqualTo(first.messageId());
        assertThat(messageRepository.count()).isEqualTo(messagesBefore + 3);
        assertThat(outboxAfterFirstSend).isEqualTo(outboxBefore + 2);
        assertThat(outboxAfterDuplicate).isEqualTo(outboxAfterFirstSend + 1);

        var latest = messageService.getMessages(bob.user().id(), conversationId,
                null, null, 2);
        assertThat(latest.items()).extracting("messageId")
                .containsExactly(second.messageId(), third.messageId());
        assertThat(latest.hasMore()).isTrue();

        var before = messageService.getMessages(bob.user().id(), conversationId,
                second.messageId(), null, 30);
        assertThat(before.items()).extracting("messageId")
                .containsExactly(first.messageId());

        var after = messageService.getMessages(bob.user().id(), conversationId,
                null, first.messageId(), 30);
        assertThat(after.items()).extracting("messageId")
                .containsExactly(second.messageId(), third.messageId());

        assertThatThrownBy(() -> messageService.send(
                outsider.user().id(), conversationId,
                request(UUID.randomUUID().toString(), "forbidden")))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("not a participant");
    }

    private AuthService.AuthResponse user(String prefix) {
        return authService.register(authRequest(unique(prefix)), deviceInfo());
    }

    private SendChatMessageRequest request(String clientId, String content) {
        return new SendChatMessageRequest(
                clientId, MessageEntity.MessageType.TEXT, content, null, java.util.List.of());
    }

    private AuthService.AuthRequest authRequest(String username) {
        return new AuthService.AuthRequest(username, "secret12", "integration-test");
    }

    private com.namnn.myrealtimechat.auth.DeviceSessionService.DeviceInfo deviceInfo() {
        return new com.namnn.myrealtimechat.auth.DeviceSessionService.DeviceInfo(
                "integration-test", "JUnit", "127.0.0.1");
    }

    private String unique(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}
