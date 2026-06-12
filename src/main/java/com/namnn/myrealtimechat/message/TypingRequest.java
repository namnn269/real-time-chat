package com.namnn.myrealtimechat.message;

import jakarta.validation.constraints.NotNull;

public record TypingRequest(@NotNull Boolean typing) {}
