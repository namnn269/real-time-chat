package com.namnn.myrealtimechat.message;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SendChatMessageRequest(
        @jakarta.validation.constraints.NotBlank @Size(max = 100) String clientMessageId,
        @NotNull MessageEntity.MessageType messageType,
        @Size(max = 5000) String content,
        Long replyToMessageId,
        @Size(max = 10) List<Long> attachmentIds
) {}
