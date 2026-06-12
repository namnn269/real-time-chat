package com.namnn.myrealtimechat.user;

public record UserView(Long id, String username, String displayName, String avatarUrl) {
    public static UserView from(UserEntity user) {
        return new UserView(user.getId(), user.getUsername(), user.getDisplayName(), user.getAvatarUrl());
    }
}
