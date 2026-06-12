package com.namnn.myrealtimechat.realtime;

import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;

@Component
@RequiredArgsConstructor
public class WebSocketSessionListener {
    private final LocalWebSocketSessionRegistry sessionRegistry;
    private final PresenceService presenceService;

    @EventListener
    public void connected(SessionConnectedEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        Principal user = accessor.getUser();
        if (user != null && accessor.getSessionId() != null) {
            Long userId = Long.valueOf(user.getName());
            sessionRegistry.add(userId, accessor.getSessionId());
            presenceService.connected(userId);
        }
    }

    @EventListener
    public void disconnected(SessionDisconnectEvent event) {
        Principal user = event.getUser();
        if (user != null) {
            sessionRegistry.remove(Long.valueOf(user.getName()), event.getSessionId());
        }
    }
}
