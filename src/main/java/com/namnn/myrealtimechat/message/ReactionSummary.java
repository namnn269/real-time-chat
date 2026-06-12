package com.namnn.myrealtimechat.message;

import java.util.List;

public record ReactionSummary(
        String reaction,
        long count,
        boolean reactedByMe,
        List<Long> userIds
) {}
