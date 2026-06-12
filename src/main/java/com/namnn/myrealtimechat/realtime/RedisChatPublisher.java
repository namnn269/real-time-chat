package com.namnn.myrealtimechat.realtime;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import com.namnn.myrealtimechat.config.ChatProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class RedisChatPublisher {
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final ChatProperties properties;

    public void publish(RedisChatEvent event) {
        try {
            redisTemplate.convertAndSend(properties.redis().channel(), objectMapper.writeValueAsString(event));
            log.debug("Published realtime event type={} id={} channel={}",
                    event.event().eventType(), event.event().eventId(), properties.redis().channel());
        } catch (JacksonException exception) {
            throw new IllegalStateException("Cannot serialize realtime event", exception);
        }
    }

    public void publishRaw(String payload) {
        redisTemplate.convertAndSend(properties.redis().channel(), payload);
    }
}
