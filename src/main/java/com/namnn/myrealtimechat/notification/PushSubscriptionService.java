package com.namnn.myrealtimechat.notification;

import com.namnn.myrealtimechat.config.ChatProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class PushSubscriptionService {
    private final PushSubscriptionRepository repository;
    private final ChatProperties properties;

    @Transactional
    public void save(Long userId, PushSubscriptionRequest request) {
        String endpointHash = hash(request.endpoint());
        LocalDateTime now = LocalDateTime.now();
        PushSubscriptionEntity subscription = repository.findByEndpointHash(endpointHash)
                .orElseGet(() -> PushSubscriptionEntity.builder()
                        .endpointHash(endpointHash)
                        .createdAt(now)
                        .build());
        subscription.setUserId(userId);
        subscription.setEndpoint(request.endpoint());
        subscription.setP256dhKey(request.keys().p256dh());
        subscription.setAuthSecret(request.keys().auth());
        subscription.setUpdatedAt(now);
        repository.save(subscription);
    }

    @Transactional
    public void delete(Long userId, DeletePushSubscriptionRequest request) {
        repository.findByEndpointHash(hash(request.endpoint()))
                .filter(subscription -> subscription.getUserId().equals(userId))
                .ifPresent(repository::delete);
    }

    public PushConfiguration configuration() {
        return new PushConfiguration(
                properties.push().enabled() && !properties.push().publicKey().isBlank(),
                properties.push().publicKey()
        );
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256")
                            .digest(value.getBytes(StandardCharsets.UTF_8))
            );
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    public record PushKeys(@NotBlank String p256dh, @NotBlank String auth) {}

    public record PushSubscriptionRequest(
            @NotBlank String endpoint,
            @NotNull @Valid PushKeys keys
    ) {}

    public record DeletePushSubscriptionRequest(@NotBlank String endpoint) {}

    public record PushConfiguration(boolean enabled, String publicKey) {}
}
