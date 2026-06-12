package com.namnn.myrealtimechat.realtime;

import com.namnn.myrealtimechat.common.ApiException;
import com.namnn.myrealtimechat.config.ChatProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MessageRateLimiterTest {
    @Mock
    StringRedisTemplate redisTemplate;

    MessageRateLimiter limiter;

    @BeforeEach
    void setUp() {
        ChatProperties properties = new ChatProperties(
                null,
                null,
                null,
                null,
                new ChatProperties.RateLimit(30, 60),
                null,
                null,
                null,
                null
        );
        limiter = new MessageRateLimiter(redisTemplate, properties);
    }

    @Test
    void allowsMessageUnderLimit() {
        when(redisTemplate.execute(any(), anyList(), anyString(), anyString())).thenReturn(1L);
        limiter.check(1L);
    }

    @Test
    void rejectsMessageOverLimit() {
        when(redisTemplate.execute(any(), anyList(), anyString(), anyString())).thenReturn(0L);

        assertThatThrownBy(() -> limiter.check(1L))
                .isInstanceOf(ApiException.class)
                .extracting("code")
                .isEqualTo("MESSAGE_RATE_LIMITED");
    }

    @Test
    void failsClosedWhenRedisIsUnavailable() {
        when(redisTemplate.execute(any(), anyList(), anyString(), anyString()))
                .thenThrow(new IllegalStateException("Redis unavailable"));

        assertThatThrownBy(() -> limiter.check(1L))
                .isInstanceOf(ApiException.class)
                .extracting("code")
                .isEqualTo("RATE_LIMIT_UNAVAILABLE");
    }
}
