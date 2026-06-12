package com.namnn.myrealtimechat.message;

import com.namnn.myrealtimechat.outbox.OutboxService;
import com.namnn.myrealtimechat.realtime.RealtimeEvent;
import com.namnn.myrealtimechat.realtime.RedisChatEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Set;

@Service
@RequiredArgsConstructor
public class MessageEventService {
    private final OutboxService outboxService;
    private final ObjectMapper objectMapper;

    public void enqueue(
            ChatMessageDto message,
            RealtimeEvent.EventType eventType,
            Set<Long> recipients
    ) {
        RealtimeEvent<JsonNode> event = RealtimeEvent.create(
                eventType,
                objectMapper.valueToTree(message)
        );
        outboxService.enqueue(
                "MESSAGE",
                message.messageId(),
                new RedisChatEvent(recipients, "/queue/messages", event)
        );
    }
}
