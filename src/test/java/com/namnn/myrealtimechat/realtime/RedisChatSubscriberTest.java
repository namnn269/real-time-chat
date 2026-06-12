package com.namnn.myrealtimechat.realtime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.Set;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RedisChatSubscriberTest {
    @Mock
    WebSocketPushService pushService;

    ObjectMapper objectMapper;
    RedisChatSubscriber subscriber;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        subscriber = new RedisChatSubscriber(objectMapper, pushService);
    }

    @Test
    void routesSupportedMessageEvent() {
        subscriber.onMessage(json("/queue/messages"));
        verify(pushService).push(any(RedisChatEvent.class));
    }

    @Test
    void ignoresMismatchedDestination() {
        subscriber.onMessage(json("/queue/presence"));
        verifyNoInteractions(pushService);
    }

    @Test
    void ignoresMalformedJsonWithoutThrowing() {
        subscriber.onMessage("{not-json");
        verifyNoInteractions(pushService);
    }

    private String json(String destination) {
        RealtimeEvent<tools.jackson.databind.JsonNode> event = RealtimeEvent.create(
                RealtimeEvent.EventType.MESSAGE_CREATED,
                objectMapper.valueToTree(Map.of("messageId", 1))
        );
        return objectMapper.writeValueAsString(
                new RedisChatEvent(Set.of(1L), destination, event)
        );
    }
}
