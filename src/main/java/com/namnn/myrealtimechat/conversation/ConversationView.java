package com.namnn.myrealtimechat.conversation;

import com.namnn.myrealtimechat.message.MessageView;
import com.namnn.myrealtimechat.user.UserView;

import java.time.LocalDateTime;
import java.util.List;

public record ConversationView(
        Long id,
        ConversationEntity.ConversationType type,
        String title,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Long lastMessageId,
        int unreadCount,
        Long lastReadMessageId,
        List<ParticipantView> participants,
        MessageView lastMessage
) {
    public record ParticipantView(UserView user, ConversationParticipantEntity.ParticipantRole role) {}
}
