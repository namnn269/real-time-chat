package com.namnn.myrealtimechat.outbox;

import com.namnn.myrealtimechat.config.ChatProperties;
import com.namnn.myrealtimechat.realtime.RedisChatPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherJobTest {
    @Mock
    OutboxEventRepository repository;
    @Mock
    RedisChatPublisher publisher;

    OutboxPublisherJob job;

    @BeforeEach
    void setUp() {
        ChatProperties properties = new ChatProperties(
                null, null, null, null, null, null,
                new ChatProperties.Outbox(true, 25, 1000),
                null,
                null);
        job = new OutboxPublisherJob(repository, publisher, properties);
    }

    @Test
    void marksPublishedAfterRedisAcceptsPayload() {
        OutboxEventEntity event = event();
        when(repository.lockNextBatch(25)).thenReturn(List.of(event));

        job.publishBatch();

        verify(publisher).publishRaw("{}");
        assertThat(event.getStatus()).isEqualTo(OutboxEventEntity.OutboxStatus.PUBLISHED);
        assertThat(event.getPublishedAt()).isNotNull();
    }

    @Test
    void keepsEventNewAndIncrementsRetryWhenRedisFails() {
        OutboxEventEntity event = event();
        when(repository.lockNextBatch(25)).thenReturn(List.of(event));
        doThrow(new IllegalStateException("redis unavailable")).when(publisher).publishRaw("{}");

        job.publishBatch();

        assertThat(event.getStatus()).isEqualTo(OutboxEventEntity.OutboxStatus.NEW);
        assertThat(event.getRetryCount()).isEqualTo(1);
    }

    private OutboxEventEntity event() {
        return OutboxEventEntity.builder()
                .payload("{}")
                .status(OutboxEventEntity.OutboxStatus.NEW)
                .retryCount(0)
                .build();
    }
}
