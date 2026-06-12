package com.namnn.myrealtimechat;

import com.namnn.myrealtimechat.config.ChatProperties;

import java.util.List;

public final class TestProperties {
    private TestProperties() {}

    public static ChatProperties create(boolean pushEnabled) {
        return new ChatProperties(
                new ChatProperties.Jwt("test-secret", 900, 2_592_000),
                new ChatProperties.Cors(List.of("http://localhost")),
                new ChatProperties.Websocket(List.of("http://localhost")),
                new ChatProperties.Redis("chat:test"),
                new ChatProperties.RateLimit(30, 60),
                new ChatProperties.Presence(60, 20_000),
                new ChatProperties.Outbox(true, 100, 1_000),
                new ChatProperties.Storage(
                        "http://localhost:9000",
                        "http://localhost:9000",
                        "minioadmin",
                        "minioadmin",
                        "test-bucket",
                        10_485_760,
                        900
                ),
                new ChatProperties.Push(
                        pushEnabled,
                        "public",
                        "private",
                        "mailto:test@example.com",
                        100,
                        2_000
                )
        );
    }
}
