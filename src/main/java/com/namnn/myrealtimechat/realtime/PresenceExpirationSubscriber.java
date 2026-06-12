package com.namnn.myrealtimechat.realtime;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
@RequiredArgsConstructor
public class PresenceExpirationSubscriber implements MessageListener {
    private static final String PREFIX = "presence:user:";
    private final PresenceService presenceService;

    @Override
    public void onMessage(Message message, byte[] pattern) {
        String key = new String(message.getBody(), StandardCharsets.UTF_8);
        if (key.startsWith(PREFIX)) {
            try {
                presenceService.expired(Long.valueOf(key.substring(PREFIX.length())));
            } catch (NumberFormatException ignored) {
                // Ignore malformed keys outside this application's ownership.
            }
        }
    }
}
