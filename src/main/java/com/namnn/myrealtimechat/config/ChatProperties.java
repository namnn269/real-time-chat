package com.namnn.myrealtimechat.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "chat")
public record ChatProperties(
        Jwt jwt,
        Cors cors,
        Websocket websocket,
        Redis redis,
        RateLimit rateLimit,
        Presence presence,
        Outbox outbox,
        Storage storage,
        Push push
) {
    public record Jwt(String secret, long expirationSeconds, long refreshExpirationSeconds) {}
    public record Cors(List<String> allowedOrigins) {}
    public record Websocket(List<String> allowedOrigins) {}
    public record Redis(String channel) {}
    public record RateLimit(int messageMaxCount, long messageWindowSeconds) {}
    public record Presence(long ttlSeconds, long refreshIntervalMs) {}
    public record Outbox(boolean enabled, int batchSize, long fixedDelayMs) {}
    public record Storage(
            String endpoint,
            String publicEndpoint,
            String accessKey,
            String secretKey,
            String bucket,
            long maxFileSizeBytes,
            int presignedExpirySeconds
    ) {}
    public record Push(
            boolean enabled,
            String publicKey,
            String privateKey,
            String subject,
            int batchSize,
            long fixedDelayMs
    ) {}
}
