package com.namnn.myrealtimechat.auth;

import com.namnn.myrealtimechat.common.ApiException;
import com.namnn.myrealtimechat.user.UserEntity;
import com.namnn.myrealtimechat.user.UserRepository;
import com.namnn.myrealtimechat.user.UserView;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final DeviceSessionService deviceSessionService;

    @Transactional
    public AuthResponse register(AuthRequest request, DeviceSessionService.DeviceInfo deviceInfo) {
        String username = normalize(request.username());
        if (userRepository.existsByUsername(username)) {
            throw ApiException.badRequest("USERNAME_TAKEN", "Username is already registered");
        }
        LocalDateTime now = LocalDateTime.now();
        UserEntity user = UserEntity.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode(request.password()))
                .displayName(username)
                .status("ACTIVE")
                .createdAt(now)
                .updatedAt(now)
                .build();
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw ApiException.badRequest("USERNAME_TAKEN", "Username is already registered");
        }
        return response(deviceSessionService.issue(user, deviceInfo));
    }

    @Transactional
    public AuthResponse login(AuthRequest request, DeviceSessionService.DeviceInfo deviceInfo) {
        UserEntity user = userRepository.findByUsername(normalize(request.username()))
                .orElseThrow(() -> invalidCredentials());
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw invalidCredentials();
        }
        return response(deviceSessionService.issue(user, deviceInfo));
    }

    public AuthResponse refresh(
            RefreshRequest request,
            DeviceSessionService.DeviceInfo deviceInfo
    ) {
        return response(deviceSessionService.rotate(request.refreshToken(), deviceInfo));
    }

    public void logout(RefreshRequest request) {
        deviceSessionService.revokeByToken(request.refreshToken());
    }

    @Transactional(readOnly = true)
    public UserView me(Long userId) {
        return UserView.from(userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found")));
    }

    private AuthResponse response(DeviceSessionService.SessionTokens tokens) {
        return new AuthResponse(
                tokens.accessToken(),
                tokens.refreshToken(),
                "Bearer",
                tokens.expiresIn(),
                tokens.sessionId(),
                UserView.from(tokens.user())
        );
    }

    private String normalize(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }

    private ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid username or password");
    }

    public record AuthRequest(
            @NotBlank @Size(min = 3, max = 100) String username,
            @NotBlank @Size(min = 6, max = 72) String password,
            @Size(max = 120) String deviceName
    ) {}

    public record RefreshRequest(@NotBlank String refreshToken, @Size(max = 120) String deviceName) {}

    public record AuthResponse(
            String accessToken,
            String refreshToken,
            String tokenType,
            long expiresIn,
            Long sessionId,
            UserView user
    ) {}
}
