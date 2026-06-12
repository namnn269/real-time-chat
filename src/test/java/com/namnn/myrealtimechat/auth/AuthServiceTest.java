package com.namnn.myrealtimechat.auth;

import com.namnn.myrealtimechat.user.UserEntity;
import com.namnn.myrealtimechat.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock
    UserRepository userRepository;
    @Mock
    PasswordEncoder passwordEncoder;
    @Mock
    DeviceSessionService deviceSessionService;

    AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(userRepository, passwordEncoder, deviceSessionService);
    }

    @Test
    void registerNormalizesUsernameHashesPasswordAndReturnsToken() {
        when(passwordEncoder.encode("secret12")).thenReturn("hash");
        when(userRepository.saveAndFlush(any(UserEntity.class))).thenAnswer(invocation -> {
            UserEntity user = invocation.getArgument(0);
            user.setId(10L);
            return user;
        });
        when(deviceSessionService.issue(
                any(UserEntity.class),
                any(DeviceSessionService.DeviceInfo.class)
        )).thenAnswer(invocation -> tokens(invocation.getArgument(0)));

        AuthService.AuthResponse response =
                service.register(
                        new AuthService.AuthRequest("  Alice  ", "secret12", "Chrome"),
                        deviceInfo()
                );

        assertThat(response.accessToken()).isEqualTo("token");
        assertThat(response.user().username()).isEqualTo("alice");
        verify(passwordEncoder).encode("secret12");
        verify(userRepository).saveAndFlush(argThat(user ->
                user.getUsername().equals("alice")
                        && user.getPasswordHash().equals("hash")
                        && user.getDisplayName().equals("alice")));
    }

    @Test
    void loginVerifiesHashAndReturnsToken() {
        UserEntity user = UserEntity.builder()
                .id(1L)
                .username("alice")
                .passwordHash("hash")
                .displayName("Alice")
                .build();
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secret12", "hash")).thenReturn(true);
        when(deviceSessionService.issue(user, deviceInfo())).thenReturn(tokens(user));

        AuthService.AuthResponse response =
                service.login(
                        new AuthService.AuthRequest("ALICE", "secret12", "Chrome"),
                        deviceInfo()
                );

        assertThat(response.accessToken()).isEqualTo("token");
        assertThat(response.user().id()).isEqualTo(1L);
    }

    private DeviceSessionService.DeviceInfo deviceInfo() {
        return new DeviceSessionService.DeviceInfo("Chrome", "JUnit", "127.0.0.1");
    }

    private DeviceSessionService.SessionTokens tokens(UserEntity user) {
        return new DeviceSessionService.SessionTokens(
                "token",
                "refresh-token",
                900,
                10L,
                user
        );
    }
}
