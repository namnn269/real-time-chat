package com.namnn.myrealtimechat.message;

import com.namnn.myrealtimechat.auth.CurrentUser;
import com.namnn.myrealtimechat.common.ApiResponse;
import com.namnn.myrealtimechat.receipt.ReceiptService;
import com.namnn.myrealtimechat.receipt.MarkReadRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/conversations/{conversationId}")
@RequiredArgsConstructor
public class MessageController {
    private final MessageService messageService;
    private final MessageMutationService mutationService;
    private final ReceiptService receiptService;
    private final CurrentUser currentUser;

    @GetMapping("/messages")
    public ApiResponse<MessageService.MessagePage> messages(
            @PathVariable Long conversationId,
            @RequestParam(required = false) Long beforeMessageId,
            @RequestParam(required = false) Long afterMessageId,
            @RequestParam(defaultValue = "30") int limit) {
        return ApiResponse.ok(messageService.getMessages(
                currentUser.id(), conversationId, beforeMessageId, afterMessageId, limit));
    }

    @PostMapping("/read")
    public ApiResponse<ReceiptService.ReadResult> markRead(
            @PathVariable Long conversationId,
            @Valid @RequestBody MarkReadRequest request) {
        return ApiResponse.ok(receiptService.markRead(currentUser.id(), conversationId, request));
    }

    @PatchMapping("/messages/{messageId}")
    public ApiResponse<ChatMessageDto> edit(
            @PathVariable Long conversationId,
            @PathVariable Long messageId,
            @Valid @RequestBody EditMessageRequest request
    ) {
        return ApiResponse.ok(mutationService.edit(
                currentUser.id(), conversationId, messageId, request));
    }

    @DeleteMapping("/messages/{messageId}")
    public ApiResponse<ChatMessageDto> delete(
            @PathVariable Long conversationId,
            @PathVariable Long messageId
    ) {
        return ApiResponse.ok(mutationService.delete(
                currentUser.id(), conversationId, messageId));
    }

    @PutMapping("/messages/{messageId}/reactions")
    public ApiResponse<ChatMessageDto> toggleReaction(
            @PathVariable Long conversationId,
            @PathVariable Long messageId,
            @Valid @RequestBody ReactionRequest request
    ) {
        return ApiResponse.ok(mutationService.toggleReaction(
                currentUser.id(), conversationId, messageId, request));
    }
}
