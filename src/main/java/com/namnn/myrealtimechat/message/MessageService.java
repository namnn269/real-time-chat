package com.namnn.myrealtimechat.message;

import com.namnn.myrealtimechat.common.ApiException;
import com.namnn.myrealtimechat.conversation.ConversationParticipantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class MessageService {
    private final MessageCommandService commandService;
    private final MessageRepository messageRepository;
    private final ConversationParticipantRepository participantRepository;
    private final MessageAssembler assembler;

    public ChatMessageDto send(Long senderId, Long conversationId, SendChatMessageRequest request) {
        try {
            return commandService.create(senderId, conversationId, request);
        } catch (DataIntegrityViolationException exception) {
            return commandService.recoverDuplicate(senderId, conversationId, request.clientMessageId())
                    .orElseThrow(() -> exception);
        }
    }

    @Transactional(readOnly = true)
    public MessagePage getMessages(Long userId, Long conversationId, Long beforeMessageId,
                                   Long afterMessageId, int requestedLimit) {
        requireMember(conversationId, userId);
        if (beforeMessageId != null && afterMessageId != null) {
            throw ApiException.badRequest("INVALID_CURSOR",
                    "beforeMessageId and afterMessageId are mutually exclusive");
        }
        int limit = Math.max(1, Math.min(requestedLimit, 100));
        PageRequest page = PageRequest.of(0, limit + 1);
        List<MessageEntity> result;
        if (beforeMessageId != null) {
            result = messageRepository.findByConversationIdAndIdLessThanOrderByIdDesc(
                    conversationId, beforeMessageId, page);
        } else if (afterMessageId != null) {
            result = messageRepository.findByConversationIdAndIdGreaterThanOrderByIdAsc(
                    conversationId, afterMessageId, page);
        } else {
            result = messageRepository.findByConversationIdOrderByIdDesc(conversationId, page);
        }
        boolean hasMore = result.size() > limit;
        List<MessageEntity> selected = new ArrayList<>(result.subList(0, Math.min(result.size(), limit)));
        if (afterMessageId == null) {
            Collections.reverse(selected);
        }
        return new MessagePage(
                assembler.toDtos(selected, userId),
                hasMore
        );
    }

    private void requireMember(Long conversationId, Long userId) {
        participantRepository.findByConversationIdAndUserId(conversationId, userId)
                .filter(participant -> participant.getLeftAt() == null)
                .orElseThrow(() -> ApiException.forbidden(
                        "You are not a participant in this conversation"));
    }

    public record MessagePage(List<ChatMessageDto> items, boolean hasMore) {}
}
