package com.namnn.myrealtimechat.receipt;

import jakarta.validation.constraints.NotNull;

public record MarkReadRequest(@NotNull Long lastReadMessageId) {}
