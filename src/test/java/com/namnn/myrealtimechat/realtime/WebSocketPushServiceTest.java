package com.namnn.myrealtimechat.realtime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.Set;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WebSocketPushServiceTest {
    @Mock
    SimpMessagingTemplate messagingTemplate;
    @Mock
    LocalWebSocketSessionRegistry sessionRegistry;

    WebSocketPushService service;

    @BeforeEach
    void setUp() {
        service = new WebSocketPushService(messagingTemplate, sessionRegistry);
    }

    @Test
    void pushesOnlyToRecipientsConnectedOnLocalInstance() {
        when(sessionRegistry.hasUser(1L)).thenReturn(true);
        when(sessionRegistry.hasUser(2L)).thenReturn(false);
        RealtimeEvent<tools.jackson.databind.JsonNode> event = RealtimeEvent.create(
                RealtimeEvent.EventType.MESSAGE_CREATED,
                new ObjectMapper().valueToTree(Map.of("messageId", 10))
        );

        service.push(new RedisChatEvent(Set.of(1L, 2L), "/queue/messages", event));

        verify(messagingTemplate).convertAndSendToUser("1", "/queue/messages", event);
        verify(messagingTemplate, never())
                .convertAndSendToUser(eq("2"), anyString(), any());
    }

    @Test
    void preservesConversationDestination() {
        when(sessionRegistry.hasUser(1L)).thenReturn(true);
        RealtimeEvent<tools.jackson.databind.JsonNode> event = RealtimeEvent.create(
                RealtimeEvent.EventType.CONVERSATION_UPDATED,
                new ObjectMapper().valueToTree(Map.of("conversationId", 20))
        );

        service.push(new RedisChatEvent(Set.of(1L), "/queue/conversations", event));

        verify(messagingTemplate)
                .convertAndSendToUser("1", "/queue/conversations", event);
        verify(messagingTemplate, never())
                .convertAndSendToUser(eq("1"), eq("/queue/messages"), any());
    }
}
