package com.namnn.myrealtimechat.message;

import com.namnn.myrealtimechat.attachment.AttachmentService;
import com.namnn.myrealtimechat.attachment.AttachmentView;
import com.namnn.myrealtimechat.common.ApiException;
import com.namnn.myrealtimechat.user.UserEntity;
import com.namnn.myrealtimechat.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MessageAssembler {
    private final UserRepository userRepository;
    private final AttachmentService attachmentService;
    private final MessageReactionRepository reactionRepository;

    @Transactional(readOnly = true)
    public ChatMessageDto toDto(MessageEntity message, Long viewerId) {
        return toDtos(List.of(message), viewerId).getFirst();
    }

    @Transactional(readOnly = true)
    public List<ChatMessageDto> toDtos(List<MessageEntity> messages, Long viewerId) {
        if (messages.isEmpty()) {
            return List.of();
        }
        Set<Long> messageIds = messages.stream()
                .map(MessageEntity::getId)
                .collect(Collectors.toSet());
        Map<Long, UserEntity> users = userRepository.findAllById(messages.stream()
                        .map(MessageEntity::getSenderId)
                        .collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(UserEntity::getId, Function.identity()));
        Map<Long, List<AttachmentView>> attachments =
                attachmentService.viewsByMessage(messageIds);
        Map<Long, List<ReactionSummary>> reactions =
                reactionSummaries(messageIds, viewerId);

        return messages.stream()
                .map(message -> ChatMessageDto.from(
                        message,
                        Optional.ofNullable(users.get(message.getSenderId()))
                                .orElseThrow(() -> ApiException.notFound("Sender not found")),
                        message.getStatus() == MessageEntity.MessageStatus.DELETED
                                ? List.of()
                                : attachments.getOrDefault(message.getId(), List.of()),
                        reactions.getOrDefault(message.getId(), List.of())
                ))
                .toList();
    }

    private Map<Long, List<ReactionSummary>> reactionSummaries(
            Set<Long> messageIds,
            Long viewerId
    ) {
        Map<Long, Map<String, List<MessageReactionEntity>>> grouped =
                reactionRepository.findByMessageIdIn(messageIds).stream()
                        .collect(Collectors.groupingBy(
                                MessageReactionEntity::getMessageId,
                                Collectors.groupingBy(MessageReactionEntity::getReaction)
                        ));
        Map<Long, List<ReactionSummary>> result = new HashMap<>();
        grouped.forEach((messageId, byReaction) -> result.put(
                messageId,
                byReaction.entrySet().stream()
                        .sorted(Map.Entry.comparingByKey())
                        .map(entry -> new ReactionSummary(
                                entry.getKey(),
                                entry.getValue().size(),
                                entry.getValue().stream()
                                        .anyMatch(reaction -> reaction.getUserId().equals(viewerId)),
                                entry.getValue().stream()
                                        .map(MessageReactionEntity::getUserId)
                                        .sorted()
                                        .toList()
                        ))
                        .toList()
        ));
        return result;
    }
}
