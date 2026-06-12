package com.namnn.myrealtimechat.message;

import com.namnn.myrealtimechat.common.ApiException;
import com.namnn.myrealtimechat.conversation.ConversationParticipantEntity;
import com.namnn.myrealtimechat.conversation.ConversationParticipantRepository;
import com.namnn.myrealtimechat.receipt.MarkReadRequest;
import com.namnn.myrealtimechat.receipt.ReceiptService;
import com.namnn.myrealtimechat.realtime.RealtimeErrorDto;
import com.namnn.myrealtimechat.realtime.RealtimeEvent;
import com.namnn.myrealtimechat.realtime.RedisChatEvent;
import com.namnn.myrealtimechat.realtime.RedisChatPublisher;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.support.MethodArgumentNotValidException;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Controller
@RequiredArgsConstructor
@Slf4j
public class MessageWebSocketController {
    private static final Pattern CONVERSATION_DESTINATION =
            Pattern.compile("^/app/conversations/(\\d+)/(?:messages|typing|read)$");

    private final MessageService messageService;
    private final ReceiptService receiptService;
    private final ConversationParticipantRepository participantRepository;
    private final RedisChatPublisher publisher;
    private final ObjectMapper objectMapper;

    @MessageMapping("/conversations/{conversationId}/messages")
    public void send(@DestinationVariable Long conversationId,
                     @Valid @Payload SendChatMessageRequest request,
                     Principal principal) {
        messageService.send(userId(principal), conversationId, request);
    }

    @MessageMapping("/conversations/{conversationId}/read")
    public void read(@DestinationVariable Long conversationId,
                     @Valid @Payload MarkReadRequest request,
                     Principal principal) {
        receiptService.markRead(userId(principal), conversationId, request);
    }

    @MessageMapping("/conversations/{conversationId}/typing")
    public void typing(@DestinationVariable Long conversationId,
                       @Valid @Payload TypingRequest request,
                       Principal principal) {
        Long userId = userId(principal);
        participantRepository.findByConversationIdAndUserId(conversationId, userId)
                .filter(participant -> participant.getLeftAt() == null)
                .orElseThrow(() -> ApiException.forbidden(
                        "You are not a participant in this conversation"));
        Set<Long> recipients = participantRepository
                .findByConversationIdAndLeftAtIsNull(conversationId).stream()
                .map(ConversationParticipantEntity::getUserId)
                .filter(id -> !id.equals(userId))
                .collect(Collectors.toSet());
        RealtimeEvent<JsonNode> event = RealtimeEvent.create(
                RealtimeEvent.EventType.TYPING,
                objectMapper.valueToTree(Map.of(
                        "conversationId", conversationId,
                        "userId", userId,
                        "typing", request.typing()
                ))
        );
        publisher.publish(new RedisChatEvent(recipients, "/queue/messages", event));
    }

    @MessageExceptionHandler(ApiException.class)
    @SendToUser("/queue/errors")
    public RealtimeEvent<RealtimeErrorDto> apiError(ApiException exception, Message<?> message) {
        ErrorContext context = errorContext(message);
        return errorEvent(mapCode(exception), exception.getMessage(), context);
    }

    @MessageExceptionHandler(MethodArgumentNotValidException.class)
    @SendToUser("/queue/errors")
    public RealtimeEvent<RealtimeErrorDto> validationError(
            MethodArgumentNotValidException exception,
            Message<?> message
    ) {
        ErrorContext context = errorContext(message);
        return errorEvent("INVALID_MESSAGE", "Message validation failed", context);
    }

    @MessageExceptionHandler(Throwable.class)
    @SendToUser("/queue/errors")
    public RealtimeEvent<RealtimeErrorDto> unexpectedError(Throwable exception, Message<?> message) {
        ErrorContext context = errorContext(message);
        log.error("Unexpected WebSocket message handling failure", exception);
        return errorEvent("INTERNAL_ERROR", "An unexpected error occurred", context);
    }

    private RealtimeEvent<RealtimeErrorDto> errorEvent(
            String code,
            String message,
            ErrorContext context
    ) {
        return RealtimeEvent.create(
                RealtimeEvent.EventType.ERROR,
                new RealtimeErrorDto(
                        code,
                        message,
                        context.conversationId(),
                        context.clientMessageId()
                )
        );
    }

    private String mapCode(ApiException exception) {
        return switch (exception.getCode()) {
            case "MESSAGE_RATE_LIMITED" -> "RATE_LIMITED";
            case "FORBIDDEN" -> "CONVERSATION_ACCESS_DENIED";
            case "NOT_FOUND" -> "CONVERSATION_NOT_FOUND";
            case "UNAUTHORIZED", "INVALID_TOKEN", "MISSING_TOKEN" -> "UNAUTHORIZED";
            case "RATE_LIMIT_UNAVAILABLE" -> "INTERNAL_ERROR";
            default -> "INVALID_MESSAGE";
        };
    }

    private ErrorContext errorContext(Message<?> message) {
        Long conversationId = conversationId(
                SimpMessageHeaderAccessor.getDestination(message.getHeaders())
        );
        String clientMessageId = clientMessageId(message.getPayload());
        return new ErrorContext(conversationId, clientMessageId);
    }

    private Long conversationId(String destination) {
        if (destination == null) {
            return null;
        }
        Matcher matcher = CONVERSATION_DESTINATION.matcher(destination);
        return matcher.matches() ? Long.valueOf(matcher.group(1)) : null;
    }

    private String clientMessageId(Object payload) {
        if (payload instanceof SendChatMessageRequest request) {
            return request.clientMessageId();
        }
        String json;
        if (payload instanceof byte[] bytes) {
            json = new String(bytes, StandardCharsets.UTF_8);
        } else if (payload instanceof String string) {
            json = string;
        } else {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            JsonNode value = node == null ? null : node.get("clientMessageId");
            return value == null || value.isNull() ? null : value.stringValue();
        } catch (JacksonException exception) {
            return null;
        }
    }

    private Long userId(Principal principal) {
        if (principal == null) {
            throw new ApiException(
                    org.springframework.http.HttpStatus.UNAUTHORIZED,
                    "UNAUTHORIZED",
                    "Authenticated WebSocket session is required"
            );
        }
        return Long.valueOf(principal.getName());
    }

    private record ErrorContext(Long conversationId, String clientMessageId) {}
}
