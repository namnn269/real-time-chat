package com.namnn.myrealtimechat.auth;

import com.namnn.myrealtimechat.common.ApiException;
import com.namnn.myrealtimechat.config.ChatProperties;
import com.namnn.myrealtimechat.user.UserEntity;
import com.namnn.myrealtimechat.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DeviceSessionService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AuthSessionRepository sessionRepository;
    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final ChatProperties properties;

    @Transactional
    public SessionTokens issue(UserEntity user, DeviceInfo deviceInfo) {
        return createSession(user, normalized(deviceInfo));
    }

    @Transactional
    public SessionTokens rotate(String refreshToken, DeviceInfo deviceInfo) {
        LocalDateTime now = LocalDateTime.now();
        AuthSessionEntity current = sessionRepository.lockByTokenHash(hash(refreshToken))
                .orElseThrow(this::invalidRefreshToken);
        if (current.getRevokedAt() != null || !current.getExpiresAt().isAfter(now)) {
            throw invalidRefreshToken();
        }
        UserEntity user = userRepository.findById(current.getUserId())
                .orElseThrow(this::invalidRefreshToken);

        current.setRevokedAt(now);
        current.setLastUsedAt(now);
        SessionTokens replacement = createSession(user, normalized(deviceInfo));
        current.setReplacedBySessionId(replacement.sessionId());
        return replacement;
    }

    @Transactional
    public void revokeByToken(String refreshToken) {
        sessionRepository.lockByTokenHash(hash(refreshToken)).ifPresent(session -> {
            if (session.getRevokedAt() == null) {
                session.setRevokedAt(LocalDateTime.now());
            }
        });
    }

    @Transactional
    public void revoke(Long userId, Long sessionId) {
        AuthSessionEntity session = sessionRepository.findByIdAndUserId(sessionId, userId)
                .orElseThrow(() -> ApiException.notFound("Device session not found"));
        if (session.getRevokedAt() == null) {
            session.setRevokedAt(LocalDateTime.now());
        }
    }

    @Transactional(readOnly = true)
    public List<DeviceSessionView> list(Long userId) {
        LocalDateTime now = LocalDateTime.now();
        return sessionRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(session -> new DeviceSessionView(
                        session.getId(),
                        session.getDeviceName(),
                        session.getIpAddress(),
                        session.getCreatedAt(),
                        session.getLastUsedAt(),
                        session.getExpiresAt(),
                        session.getRevokedAt() == null && session.getExpiresAt().isAfter(now)
                ))
                .toList();
    }

    private SessionTokens createSession(UserEntity user, DeviceInfo deviceInfo) {
        LocalDateTime now = LocalDateTime.now();
        String refreshToken = randomToken();
        AuthSessionEntity session = sessionRepository.saveAndFlush(AuthSessionEntity.builder()
                .userId(user.getId())
                .tokenHash(hash(refreshToken))
                .deviceName(deviceInfo.deviceName())
                .userAgent(deviceInfo.userAgent())
                .ipAddress(deviceInfo.ipAddress())
                .expiresAt(now.plusSeconds(properties.jwt().refreshExpirationSeconds()))
                .lastUsedAt(now)
                .createdAt(now)
                .build());
        return new SessionTokens(
                jwtService.createAccessToken(user),
                refreshToken,
                properties.jwt().expirationSeconds(),
                session.getId(),
                user
        );
    }

    private DeviceInfo normalized(DeviceInfo deviceInfo) {
        String deviceName = deviceInfo.deviceName() == null || deviceInfo.deviceName().isBlank()
                ? "Unknown device"
                : limit(deviceInfo.deviceName().trim(), 120);
        return new DeviceInfo(
                deviceName,
                limit(deviceInfo.userAgent(), 500),
                limit(deviceInfo.ipAddress(), 64)
        );
    }

    private String limit(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private String randomToken() {
        byte[] bytes = new byte[48];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String token) {
        if (token == null || token.isBlank()) {
            throw invalidRefreshToken();
        }
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256")
                            .digest(token.getBytes(StandardCharsets.UTF_8))
            );
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private ApiException invalidRefreshToken() {
        return new ApiException(
                HttpStatus.UNAUTHORIZED,
                "INVALID_REFRESH_TOKEN",
                "Refresh token is invalid or expired"
        );
    }

    public record DeviceInfo(String deviceName, String userAgent, String ipAddress) {}

    public record SessionTokens(
            String accessToken,
            String refreshToken,
            long expiresIn,
            Long sessionId,
            UserEntity user
    ) {}

    public record DeviceSessionView(
            Long id,
            String deviceName,
            String ipAddress,
            LocalDateTime createdAt,
            LocalDateTime lastUsedAt,
            LocalDateTime expiresAt,
            boolean active
    ) {}
}
