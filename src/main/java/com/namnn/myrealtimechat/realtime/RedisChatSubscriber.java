package com.namnn.myrealtimechat.realtime;

import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class RedisChatSubscriber {
    private final ObjectMapper objectMapper;
    private final WebSocketPushService pushService;

    public void onMessage(String payload) {
        RedisChatEvent event;
        try {
            event = objectMapper.readValue(payload, RedisChatEvent.class);
        } catch (RuntimeException exception) {
            log.warn("Ignored malformed Redis chat event: {}", exception.getMessage());
            return;
        }

        if (!isSupportedRoute(event)) {
            log.warn("Ignored realtime event with invalid route type={} destination={}",
                    event.event() == null ? null : event.event().eventType(),
                    event.destination());
            return;
        }

        try {
            pushService.push(event);
        } catch (RuntimeException exception) {
            log.error("Failed to push realtime event eventId={} type={}",
                    event.event().eventId(), event.event().eventType(), exception);
        }
    }

    private boolean isSupportedRoute(RedisChatEvent event) {
        if (event == null || event.event() == null || event.recipientIds() == null
                || event.destination() == null) {
            return false;
        }
        return switch (event.event().eventType()) {
            case MESSAGE_CREATED, MESSAGE_UPDATED, MESSAGE_DELETED, TYPING, READ_RECEIPT ->
                    event.destination().equals("/queue/messages");
            case CONVERSATION_UPDATED -> event.destination().equals("/queue/conversations");
            case PRESENCE_CHANGED -> event.destination().equals("/queue/presence");
            case ERROR -> event.destination().equals("/queue/errors");
        };
    }
}
