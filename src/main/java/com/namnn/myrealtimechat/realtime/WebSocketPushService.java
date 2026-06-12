package com.namnn.myrealtimechat.realtime;

import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class WebSocketPushService {
    private final SimpMessagingTemplate messagingTemplate;
    private final LocalWebSocketSessionRegistry sessionRegistry;

    public void push(RedisChatEvent redisEvent) {
        for (Long recipientId : redisEvent.recipientIds()) {
            if (sessionRegistry.hasUser(recipientId)) {
                messagingTemplate.convertAndSendToUser(
                        recipientId.toString(),
                        redisEvent.destination(),
                        redisEvent.event()
                );
            }
        }
    }

    public void pushError(Long userId, RealtimeEvent<?> event) {
        messagingTemplate.convertAndSendToUser(userId.toString(), "/queue/errors", event);
    }
}
