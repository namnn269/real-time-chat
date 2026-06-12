package com.namnn.myrealtimechat.auth;

import com.namnn.myrealtimechat.common.ApiException;
import com.namnn.myrealtimechat.realtime.PresenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;

import java.security.Principal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WebSocketAuthInterceptorTest {
    @Mock
    JwtService jwtService;
    @Mock
    PresenceService presenceService;
    @Mock
    MessageChannel channel;

    WebSocketAuthInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new WebSocketAuthInterceptor(jwtService, presenceService);
    }

    @Test
    void authenticatesAuthorizationBearerHeader() {
        when(jwtService.validateAndGetUserId("token")).thenReturn(42L);

        Message<?> result = interceptor.preSend(connect("Authorization", "Bearer token"), channel);

        Principal principal = SimpMessageHeaderAccessor.getUser(result.getHeaders());
        assertThat(principal).isNotNull();
        assertThat(principal.getName()).isEqualTo("42");
    }

    @Test
    void authenticatesAccessTokenHeader() {
        when(jwtService.validateAndGetUserId("token")).thenReturn(7L);

        Message<?> result = interceptor.preSend(connect("access_token", "token"), channel);

        assertThat(SimpMessageHeaderAccessor.getUser(result.getHeaders()).getName()).isEqualTo("7");
    }

    @Test
    void rejectsInvalidToken() {
        when(jwtService.validateAndGetUserId("bad"))
                .thenThrow(new IllegalArgumentException("invalid"));

        assertThatThrownBy(() ->
                interceptor.preSend(connect("Authorization", "Bearer bad"), channel))
                .isInstanceOf(ApiException.class)
                .extracting("code")
                .isEqualTo("UNAUTHORIZED");
    }

    @Test
    void rejectsExpiredToken() {
        when(jwtService.validateAndGetUserId("expired"))
                .thenThrow(new IllegalArgumentException("expired"));

        assertThatThrownBy(() ->
                interceptor.preSend(connect("access_token", "expired"), channel))
                .isInstanceOf(ApiException.class)
                .extracting("code")
                .isEqualTo("UNAUTHORIZED");
    }

    @Test
    void rejectsSendFrameWithoutAuthenticatedPrincipal() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setDestination("/app/conversations/1/messages");
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(
                new byte[0],
                accessor.getMessageHeaders()
        );

        assertThatThrownBy(() -> interceptor.preSend(message, channel))
                .isInstanceOf(ApiException.class)
                .extracting("code")
                .isEqualTo("UNAUTHORIZED");
        verifyNoInteractions(presenceService);
    }

    private Message<byte[]> connect(String header, String value) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setNativeHeader(header, value);
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}
