package com.namnn.myrealtimechat.realtime;

import com.namnn.myrealtimechat.config.ChatProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.ObjectMapper;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RedisChatPublisherTest {
    @Mock
    StringRedisTemplate redisTemplate;

    RedisChatPublisher publisher;

    @BeforeEach
    void setUp() {
        ChatProperties properties = new ChatProperties(
                null,
                null,
                null,
                new ChatProperties.Redis("chat:test"),
                null,
                null,
                null,
                null,
                null
        );
        publisher = new RedisChatPublisher(redisTemplate, new ObjectMapper(), properties);
    }

    @Test
    void serializesEventAndPublishesConfiguredChannel() {
        ObjectMapper objectMapper = new ObjectMapper();
        RealtimeEvent<tools.jackson.databind.JsonNode> event = RealtimeEvent.create(
                RealtimeEvent.EventType.MESSAGE_CREATED,
                objectMapper.valueToTree(java.util.Map.of("messageId", 10))
        );
        RedisChatEvent redisEvent = new RedisChatEvent(Set.of(1L), "/queue/messages", event);

        publisher.publish(redisEvent);

        verify(redisTemplate).convertAndSend(eq("chat:test"), startsWith("{"));
    }
}
