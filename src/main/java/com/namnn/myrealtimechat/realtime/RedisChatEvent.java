package com.namnn.myrealtimechat.realtime;

import tools.jackson.databind.JsonNode;

import java.util.Set;

public record RedisChatEvent(
        Set<Long> recipientIds,
        String destination,
        RealtimeEvent<JsonNode> event
) {}
