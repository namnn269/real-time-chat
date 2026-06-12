package com.namnn.myrealtimechat.auth;

import com.namnn.myrealtimechat.common.ApiException;
import com.namnn.myrealtimechat.realtime.PresenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class WebSocketAuthInterceptor implements ChannelInterceptor {
    private final JwtService jwtService;
    private final PresenceService presenceService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = StompHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        boolean rebuilt = false;
        if (accessor == null) {
            accessor = StompHeaderAccessor.wrap(message);
            rebuilt = true;
        }

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            authenticate(accessor);
        } else if (requiresAuthentication(accessor.getCommand()) && accessor.getUser() == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED",
                    "Authenticated WebSocket session is required");
        } else if (accessor.getUser() != null) {
            presenceService.refresh(Long.valueOf(accessor.getUser().getName()));
        }

        return rebuilt
                ? MessageBuilder.createMessage(message.getPayload(), accessor.getMessageHeaders())
                : message;
    }

    private void authenticate(StompHeaderAccessor accessor) {
        String token = resolveToken(accessor);
        Long userId;
        try {
            userId = jwtService.validateAndGetUserId(token);
        } catch (RuntimeException exception) {
            log.warn("Rejected WebSocket CONNECT because JWT validation failed");
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "WebSocket token is invalid");
        }
        accessor.setUser(new UsernamePasswordAuthenticationToken(userId.toString(), null, List.of()));
    }

    private String resolveToken(StompHeaderAccessor accessor) {
        String authorization = accessor.getFirstNativeHeader("Authorization");
        if (authorization != null && authorization.startsWith("Bearer ")) {
            return authorization.substring(7).trim();
        }
        String accessToken = accessor.getFirstNativeHeader("access_token");
        if (accessToken != null && !accessToken.isBlank()) {
            return accessToken.startsWith("Bearer ")
                    ? accessToken.substring(7).trim()
                    : accessToken.trim();
        }
        throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED",
                "Authorization Bearer token or access_token is required for WebSocket CONNECT");
    }

    private boolean requiresAuthentication(StompCommand command) {
        return command != null && command != StompCommand.CONNECT;
    }
}
