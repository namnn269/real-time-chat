package com.namnn.myrealtimechat.realtime;

import java.time.Instant;
import java.util.UUID;

public record RealtimeEvent<T>(
        UUID eventId,
        EventType eventType,
        Instant occurredAt,
        T data
) {
    public static <T> RealtimeEvent<T> create(EventType eventType, T data) {
        return new RealtimeEvent<>(UUID.randomUUID(), eventType, Instant.now(), data);
    }

    public enum EventType {
        MESSAGE_CREATED,
        MESSAGE_UPDATED,
        MESSAGE_DELETED,
        CONVERSATION_UPDATED,
        TYPING,
        READ_RECEIPT,
        PRESENCE_CHANGED,
        ERROR
    }
}
