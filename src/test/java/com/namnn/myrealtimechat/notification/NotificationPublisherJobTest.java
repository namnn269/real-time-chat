package com.namnn.myrealtimechat.notification;

import com.namnn.myrealtimechat.TestProperties;
import com.namnn.myrealtimechat.realtime.PresenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationPublisherJobTest {
    @Mock
    NotificationOutboxRepository outboxRepository;
    @Mock
    PushSubscriptionRepository subscriptionRepository;
    @Mock
    PresenceService presenceService;
    @Mock
    WebPushGateway pushGateway;

    NotificationPublisherJob job;

    @BeforeEach
    void setUp() {
        job = new NotificationPublisherJob(
                outboxRepository,
                subscriptionRepository,
                presenceService,
                pushGateway,
                TestProperties.create(true)
        );
    }

    @Test
    void skipsPushWhenRecipientIsOnline() {
        NotificationOutboxEntity event = event();
        when(outboxRepository.lockNextBatch(100)).thenReturn(List.of(event));
        when(presenceService.get(2L))
                .thenReturn(new PresenceService.PresenceView(2L, true, null));

        job.publishBatch();

        assertThat(event.getStatus())
                .isEqualTo(NotificationOutboxEntity.NotificationStatus.SKIPPED);
        verifyNoInteractions(pushGateway);
    }

    @Test
    void sendsToOfflineSubscriptionsAndMarksPublished() {
        NotificationOutboxEntity event = event();
        PushSubscriptionEntity subscription = PushSubscriptionEntity.builder()
                .id(10L).userId(2L).endpoint("https://push").build();
        when(outboxRepository.lockNextBatch(100)).thenReturn(List.of(event));
        when(presenceService.get(2L))
                .thenReturn(new PresenceService.PresenceView(2L, false, null));
        when(subscriptionRepository.findByUserId(2L)).thenReturn(List.of(subscription));
        when(pushGateway.send(subscription, event.getPayload()))
                .thenReturn(new WebPushGateway.PushResult(true, false));

        job.publishBatch();

        assertThat(event.getStatus())
                .isEqualTo(NotificationOutboxEntity.NotificationStatus.SENT);
        assertThat(event.getSentAt()).isNotNull();
    }

    private NotificationOutboxEntity event() {
        return NotificationOutboxEntity.builder()
                .id(1L)
                .userId(2L)
                .notificationType("MESSAGE_CREATED")
                .payload("{\"title\":\"Alice\"}")
                .status(NotificationOutboxEntity.NotificationStatus.NEW)
                .nextAttemptAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .build();
    }
}
