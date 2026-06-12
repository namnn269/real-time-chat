package com.namnn.myrealtimechat.notification;

import com.namnn.myrealtimechat.config.ChatProperties;
import com.namnn.myrealtimechat.message.ChatMessageDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class NotificationService {
    private final NotificationOutboxRepository repository;
    private final ObjectMapper objectMapper;
    private final ChatProperties properties;

    public void enqueueMessageCreated(
            ChatMessageDto message,
            Set<Long> recipientIds
    ) {
        if (!properties.push().enabled()) {
            return;
        }
        String senderName = message.sender() == null
                ? "New message"
                : message.sender().displayName();
        String body = message.content() == null || message.content().isBlank()
                ? "Sent an attachment"
                : message.content();
        String payload;
        try {
            payload = objectMapper.writeValueAsString(Map.of(
                    "title", senderName,
                    "body", body,
                    "url", "/chat/" + message.conversationId(),
                    "tag", "conversation-" + message.conversationId()
            ));
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not serialize push notification", exception);
        }
        LocalDateTime now = LocalDateTime.now();
        recipientIds.stream()
                .filter(userId -> !userId.equals(message.senderId()))
                .forEach(userId -> repository.save(NotificationOutboxEntity.builder()
                        .userId(userId)
                        .notificationType("MESSAGE_CREATED")
                        .payload(payload)
                        .status(NotificationOutboxEntity.NotificationStatus.NEW)
                        .retryCount(0)
                        .nextAttemptAt(now)
                        .createdAt(now)
                        .build()));
    }
}
