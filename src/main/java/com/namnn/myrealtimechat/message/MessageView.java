package com.namnn.myrealtimechat.message;

import com.namnn.myrealtimechat.user.UserEntity;
import com.namnn.myrealtimechat.user.UserView;

import java.time.LocalDateTime;

public record MessageView(
        Long messageId,
        String clientMessageId,
        Long conversationId,
        Long senderId,
        UserView sender,
        MessageEntity.MessageType messageType,
        String content,
        String deliveryStatus,
        Long replyToMessageId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static MessageView from(MessageEntity message, UserEntity sender) {
        return new MessageView(
                message.getId(),
                message.getClientMessageId(),
                message.getConversationId(),
                message.getSenderId(),
                sender == null ? null : UserView.from(sender),
                message.getMessageType(),
                message.getContent(),
                message.getStatus().name(),
                message.getReplyToMessageId(),
                message.getCreatedAt(),
                message.getUpdatedAt()
        );
    }
}
