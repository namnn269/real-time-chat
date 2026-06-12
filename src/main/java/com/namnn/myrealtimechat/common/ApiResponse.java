package com.namnn.myrealtimechat.common;

public record ApiResponse<T>(T data, Object meta) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(data, null);
    }

    public static <T> ApiResponse<T> ok(T data, Object meta) {
        return new ApiResponse<>(data, meta);
    }
}
