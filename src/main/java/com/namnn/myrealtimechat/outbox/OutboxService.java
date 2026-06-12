package com.namnn.myrealtimechat.outbox;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import com.namnn.myrealtimechat.realtime.RedisChatEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class OutboxService {
    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;

    public void enqueue(String aggregateType, Long aggregateId, RedisChatEvent event) {
        try {
            repository.save(OutboxEventEntity.builder()
                    .eventType(event.event().eventType().name())
                    .aggregateType(aggregateType)
                    .aggregateId(aggregateId)
                    .payload(objectMapper.writeValueAsString(event))
                    .status(OutboxEventEntity.OutboxStatus.NEW)
                    .retryCount(0)
                    .createdAt(LocalDateTime.now())
                    .build());
        } catch (JacksonException exception) {
            throw new IllegalStateException("Cannot serialize outbox event", exception);
        }
    }
}
