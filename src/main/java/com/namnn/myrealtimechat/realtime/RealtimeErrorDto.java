package com.namnn.myrealtimechat.realtime;

public record RealtimeErrorDto(
        String code,
        String message,
        Long conversationId,
        String clientMessageId
) {}
