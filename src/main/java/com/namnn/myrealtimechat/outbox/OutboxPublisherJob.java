package com.namnn.myrealtimechat.outbox;

import com.namnn.myrealtimechat.config.ChatProperties;
import com.namnn.myrealtimechat.realtime.RedisChatPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "chat.outbox.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxPublisherJob {
    private final OutboxEventRepository repository;
    private final RedisChatPublisher publisher;
    private final ChatProperties properties;

    @Scheduled(fixedDelayString = "${chat.outbox.fixed-delay-ms:1000}")
    @Transactional
    public void publishBatch() {
        for (OutboxEventEntity event : repository.lockNextBatch(properties.outbox().batchSize())) {
            try {
                publisher.publishRaw(event.getPayload());
                event.setStatus(OutboxEventEntity.OutboxStatus.PUBLISHED);
                event.setPublishedAt(LocalDateTime.now());
            } catch (RuntimeException exception) {
                event.setRetryCount(event.getRetryCount() + 1);
            }
        }
    }
}
