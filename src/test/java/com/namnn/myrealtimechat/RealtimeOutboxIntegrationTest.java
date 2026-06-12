package com.namnn.myrealtimechat;

import com.namnn.myrealtimechat.auth.AuthService;
import com.namnn.myrealtimechat.config.ChatProperties;
import com.namnn.myrealtimechat.conversation.ConversationService;
import com.namnn.myrealtimechat.message.MessageEntity;
import com.namnn.myrealtimechat.message.MessageService;
import com.namnn.myrealtimechat.message.SendChatMessageRequest;
import com.namnn.myrealtimechat.outbox.OutboxEventEntity;
import com.namnn.myrealtimechat.outbox.OutboxEventRepository;
import com.namnn.myrealtimechat.outbox.OutboxPublisherJob;
import com.namnn.myrealtimechat.realtime.LocalWebSocketSessionRegistry;
import com.namnn.myrealtimechat.realtime.RealtimeEvent;
import com.namnn.myrealtimechat.realtime.RedisChatPublisher;
import com.namnn.myrealtimechat.realtime.RedisChatSubscriber;
import com.namnn.myrealtimechat.realtime.WebSocketPushService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

class RealtimeOutboxIntegrationTest extends AbstractIntegrationTest {
    @Autowired
    AuthService authService;

    @Autowired
    ConversationService conversationService;

    @Autowired
    MessageService messageService;

    @Autowired
    OutboxEventRepository outboxRepository;

    @Autowired
    RedisChatPublisher redisPublisher;

    @Autowired
    ChatProperties properties;

    @Autowired
    PlatformTransactionManager transactionManager;

    @Autowired
    LocalWebSocketSessionRegistry sessionRegistry;

    @MockitoSpyBean
    RedisChatSubscriber redisSubscriber;

    @MockitoSpyBean
    WebSocketPushService pushService;

    @Test
    void publishesPersistedOutboxThroughRedisSubscriberAndPushService() {
        AuthService.AuthResponse alice = user("outboxalice");
        AuthService.AuthResponse bob = user("outboxbob");
        Long conversationId = conversationService.createDirect(
                alice.user().id(),
                new ConversationService.DirectConversationRequest(bob.user().username())
        ).id();
        String clientMessageId = UUID.randomUUID().toString();

        messageService.send(
                alice.user().id(),
                conversationId,
                new SendChatMessageRequest(
                        clientMessageId,
                        MessageEntity.MessageType.TEXT,
                        "redis integration",
                        null,
                        java.util.List.of()
                )
        );

        sessionRegistry.add(alice.user().id(), "integration-alice");
        sessionRegistry.add(bob.user().id(), "integration-bob");
        clearInvocations(redisSubscriber, pushService);

        try {
            OutboxPublisherJob job =
                    new OutboxPublisherJob(outboxRepository, redisPublisher, properties);
            new TransactionTemplate(transactionManager)
                    .executeWithoutResult(status -> job.publishBatch());

            verify(redisSubscriber, timeout(5_000).atLeastOnce())
                    .onMessage(argThat(payload -> payload.contains(clientMessageId)));
            verify(pushService, timeout(5_000).atLeastOnce())
                    .push(argThat(event ->
                            event.event().eventType() == RealtimeEvent.EventType.MESSAGE_CREATED
                                    && event.event().data().has("clientMessageId")
                                    && clientMessageId.equals(
                                    event.event().data().get("clientMessageId").stringValue())
                    ));

            assertThat(outboxRepository.findAll().stream()
                    .filter(event -> event.getPayload().contains(clientMessageId))
                    .map(OutboxEventEntity::getStatus))
                    .isNotEmpty()
                    .allMatch(status -> status == OutboxEventEntity.OutboxStatus.PUBLISHED);
        } finally {
            sessionRegistry.remove(alice.user().id(), "integration-alice");
            sessionRegistry.remove(bob.user().id(), "integration-bob");
        }
    }

    private AuthService.AuthResponse user(String prefix) {
        return authService.register(new AuthService.AuthRequest(
                prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 10),
                "secret12",
                "integration-test"
        ), new com.namnn.myrealtimechat.auth.DeviceSessionService.DeviceInfo(
                "integration-test", "JUnit", "127.0.0.1"));
    }
}
