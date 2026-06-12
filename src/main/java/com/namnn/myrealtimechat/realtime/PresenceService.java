package com.namnn.myrealtimechat.realtime;

import tools.jackson.databind.ObjectMapper;
import com.namnn.myrealtimechat.config.ChatProperties;
import com.namnn.myrealtimechat.conversation.ConversationParticipantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PresenceService {
    private final StringRedisTemplate redisTemplate;
    private final ChatProperties properties;
    private final LocalWebSocketSessionRegistry sessionRegistry;
    private final ConversationParticipantRepository participantRepository;
    private final RedisChatPublisher publisher;
    private final ObjectMapper objectMapper;

    public void connected(Long userId) {
        refresh(userId);
        publish(userId, true, null);
    }

    public void refresh(Long userId) {
        redisTemplate.opsForValue().set(
                presenceKey(userId),
                "online",
                Duration.ofSeconds(properties.presence().ttlSeconds())
        );
    }

    @Scheduled(fixedDelayString = "${chat.presence.refresh-interval-ms:20000}")
    public void refreshLocalSessions() {
        sessionRegistry.connectedUsers().forEach(this::refresh);
    }

    public PresenceView get(Long userId) {
        boolean online = Boolean.TRUE.equals(redisTemplate.hasKey(presenceKey(userId)));
        String lastSeen = online ? null : redisTemplate.opsForValue().get("presence:lastseen:" + userId);
        return new PresenceView(userId, online, lastSeen);
    }

    public void expired(Long userId) {
        if (Boolean.TRUE.equals(redisTemplate.hasKey(presenceKey(userId)))) {
            return;
        }
        String lastSeen = OffsetDateTime.now().toString();
        redisTemplate.opsForValue().set("presence:lastseen:" + userId, lastSeen);
        publish(userId, false, lastSeen);
    }

    private void publish(Long userId, boolean online, String lastSeenAt) {
        Set<Long> recipients = new HashSet<>(participantRepository.findPresenceAudience(userId));
        recipients.add(userId);
        RealtimeEvent<tools.jackson.databind.JsonNode> event = RealtimeEvent.create(
                RealtimeEvent.EventType.PRESENCE_CHANGED,
                objectMapper.valueToTree(Map.of(
                        "userId", userId,
                        "online", online,
                        "lastSeenAt", lastSeenAt == null ? "" : lastSeenAt
                )));
        publisher.publish(new RedisChatEvent(recipients, "/queue/presence", event));
    }

    private String presenceKey(Long userId) {
        return "presence:user:" + userId;
    }

    public record PresenceView(Long userId, boolean online, String lastSeenAt) {}
}
