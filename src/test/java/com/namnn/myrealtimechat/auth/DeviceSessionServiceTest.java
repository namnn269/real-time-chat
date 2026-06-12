package com.namnn.myrealtimechat.auth;

import com.namnn.myrealtimechat.TestProperties;
import com.namnn.myrealtimechat.common.ApiException;
import com.namnn.myrealtimechat.user.UserEntity;
import com.namnn.myrealtimechat.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeviceSessionServiceTest {
    @Mock
    AuthSessionRepository sessionRepository;
    @Mock
    UserRepository userRepository;
    @Mock
    JwtService jwtService;

    DeviceSessionService service;
    UserEntity user;

    @BeforeEach
    void setUp() {
        service = new DeviceSessionService(
                sessionRepository,
                userRepository,
                jwtService,
                TestProperties.create(false)
        );
        user = UserEntity.builder().id(7L).username("alice").displayName("Alice").build();
        AtomicLong ids = new AtomicLong();
        lenient().when(sessionRepository.saveAndFlush(any(AuthSessionEntity.class)))
                .thenAnswer(invocation -> {
                    AuthSessionEntity session = invocation.getArgument(0);
                    session.setId(ids.incrementAndGet());
                    return session;
                });
        lenient().when(jwtService.createAccessToken(user)).thenReturn("access-token");
    }

    @Test
    void issuesOpaqueRefreshTokenAndStoresOnlyHash() {
        DeviceSessionService.SessionTokens tokens = service.issue(user, deviceInfo());

        assertThat(tokens.accessToken()).isEqualTo("access-token");
        assertThat(tokens.refreshToken()).isNotBlank();
        verify(sessionRepository).saveAndFlush(argThat(session ->
                !session.getTokenHash().equals(tokens.refreshToken())
                        && session.getTokenHash().length() == 64
                        && session.getDeviceName().equals("Browser")));
    }

    @Test
    void rotatesAndRevokesPreviousSession() {
        AuthSessionEntity current = AuthSessionEntity.builder()
                .id(10L)
                .userId(7L)
                .tokenHash("hash")
                .deviceName("Old")
                .expiresAt(LocalDateTime.now().plusDays(1))
                .lastUsedAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .build();
        when(sessionRepository.lockByTokenHash(anyString())).thenReturn(Optional.of(current));
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));

        DeviceSessionService.SessionTokens replacement =
                service.rotate("old-refresh-token", deviceInfo());

        assertThat(current.getRevokedAt()).isNotNull();
        assertThat(current.getReplacedBySessionId()).isEqualTo(replacement.sessionId());
        assertThat(replacement.refreshToken()).isNotEqualTo("old-refresh-token");
    }

    @Test
    void rejectsRevokedRefreshToken() {
        AuthSessionEntity revoked = AuthSessionEntity.builder()
                .revokedAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusDays(1))
                .build();
        when(sessionRepository.lockByTokenHash(anyString())).thenReturn(Optional.of(revoked));

        assertThatThrownBy(() -> service.rotate("revoked", deviceInfo()))
                .isInstanceOf(ApiException.class)
                .extracting("code")
                .isEqualTo("INVALID_REFRESH_TOKEN");
    }

    private DeviceSessionService.DeviceInfo deviceInfo() {
        return new DeviceSessionService.DeviceInfo("Browser", "JUnit", "127.0.0.1");
    }
}
