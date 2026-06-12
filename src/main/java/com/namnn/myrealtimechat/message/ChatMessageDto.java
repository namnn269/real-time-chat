package com.namnn.myrealtimechat.message;

import com.namnn.myrealtimechat.attachment.AttachmentView;
import com.namnn.myrealtimechat.user.UserEntity;
import com.namnn.myrealtimechat.user.UserView;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

public record ChatMessageDto(
        Long messageId,
        String clientMessageId,
        Long conversationId,
        Long senderId,
        UserView sender,
        MessageEntity.MessageType messageType,
        String content,
        String status,
        String deliveryStatus,
        Long replyToMessageId,
        List<AttachmentView> attachments,
        List<ReactionSummary> reactions,
        Instant createdAt,
        Instant updatedAt,
        Instant editedAt,
        Instant deletedAt
) {
    public static ChatMessageDto from(
            MessageEntity message,
            UserEntity sender,
            List<AttachmentView> attachments,
            List<ReactionSummary> reactions
    ) {
        return new ChatMessageDto(
                message.getId(),
                message.getClientMessageId(),
                message.getConversationId(),
                message.getSenderId(),
                sender == null ? null : UserView.from(sender),
                message.getMessageType(),
                message.getContent(),
                message.getStatus().name(),
                "SENT",
                message.getReplyToMessageId(),
                attachments,
                reactions,
                message.getCreatedAt().toInstant(ZoneOffset.UTC),
                message.getUpdatedAt().toInstant(ZoneOffset.UTC),
                instant(message.getEditedAt()),
                instant(message.getDeletedAt())
        );
    }

    private static Instant instant(java.time.LocalDateTime value) {
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }
}
