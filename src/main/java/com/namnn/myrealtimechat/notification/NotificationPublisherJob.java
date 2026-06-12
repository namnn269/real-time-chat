package com.namnn.myrealtimechat.notification;

import com.namnn.myrealtimechat.config.ChatProperties;
import com.namnn.myrealtimechat.realtime.PresenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "chat.push.enabled", havingValue = "true")
public class NotificationPublisherJob {
    private final NotificationOutboxRepository outboxRepository;
    private final PushSubscriptionRepository subscriptionRepository;
    private final PresenceService presenceService;
    private final WebPushGateway pushGateway;
    private final ChatProperties properties;

    @Scheduled(fixedDelayString = "${chat.push.fixed-delay-ms:2000}")
    @Transactional
    public void publishBatch() {
        for (NotificationOutboxEntity event :
                outboxRepository.lockNextBatch(properties.push().batchSize())) {
            publish(event);
        }
    }

    private void publish(NotificationOutboxEntity event) {
        try {
            if (presenceService.get(event.getUserId()).online()) {
                complete(event, NotificationOutboxEntity.NotificationStatus.SKIPPED);
                return;
            }
            List<PushSubscriptionEntity> subscriptions =
                    subscriptionRepository.findByUserId(event.getUserId());
            if (subscriptions.isEmpty()) {
                complete(event, NotificationOutboxEntity.NotificationStatus.SKIPPED);
                return;
            }
            boolean sent = false;
            for (PushSubscriptionEntity subscription : subscriptions) {
                WebPushGateway.PushResult result =
                        pushGateway.send(subscription, event.getPayload());
                if (result.subscriptionExpired()) {
                    subscriptionRepository.delete(subscription);
                } else if (!result.successful()) {
                    throw new IllegalStateException("Web Push provider rejected notification");
                } else {
                    sent = true;
                }
            }
            complete(
                    event,
                    sent
                            ? NotificationOutboxEntity.NotificationStatus.SENT
                            : NotificationOutboxEntity.NotificationStatus.SKIPPED
            );
        } catch (RuntimeException exception) {
            int retryCount = event.getRetryCount() + 1;
            event.setRetryCount(retryCount);
            event.setLastError(limit(exception.getMessage()));
            if (retryCount >= 8) {
                event.setStatus(NotificationOutboxEntity.NotificationStatus.FAILED);
            } else {
                event.setNextAttemptAt(LocalDateTime.now()
                        .plusSeconds(Math.min(300, 1L << retryCount)));
            }
        }
    }

    private void complete(
            NotificationOutboxEntity event,
            NotificationOutboxEntity.NotificationStatus status
    ) {
        event.setStatus(status);
        event.setSentAt(LocalDateTime.now());
        event.setLastError(null);
    }

    private String limit(String value) {
        if (value == null) {
            return null;
        }
        return value.substring(0, Math.min(value.length(), 500));
    }
}
