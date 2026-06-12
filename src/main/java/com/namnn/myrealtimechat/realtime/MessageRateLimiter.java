package com.namnn.myrealtimechat.realtime;

import com.namnn.myrealtimechat.common.ApiException;
import com.namnn.myrealtimechat.config.ChatProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MessageRateLimiter {
    private static final DefaultRedisScript<Long> SCRIPT = new DefaultRedisScript<>("""
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then
              redis.call('EXPIRE', KEYS[1], ARGV[2])
            end
            if count > tonumber(ARGV[1]) then
              return 0
            end
            return 1
            """, Long.class);

    private final StringRedisTemplate redisTemplate;
    private final ChatProperties properties;

    public void check(Long userId) {
        try {
            Long allowed = redisTemplate.execute(
                    SCRIPT,
                    List.of("rate:message:" + userId),
                    Integer.toString(properties.rateLimit().messageMaxCount()),
                    Long.toString(properties.rateLimit().messageWindowSeconds())
            );
            if (allowed == null || allowed == 0) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "MESSAGE_RATE_LIMITED",
                        "Message rate limit exceeded");
            }
        } catch (ApiException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "RATE_LIMIT_UNAVAILABLE",
                    "Message sending is temporarily unavailable");
        }
    }
}
