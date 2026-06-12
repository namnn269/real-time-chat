package com.namnn.myrealtimechat.conversation;

import com.namnn.myrealtimechat.auth.CurrentUser;
import com.namnn.myrealtimechat.common.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/conversations")
@RequiredArgsConstructor
public class ConversationController {
    private final ConversationService service;
    private final CurrentUser currentUser;

    @GetMapping
    public ApiResponse<List<ConversationView>> list() {
        return ApiResponse.ok(service.list(currentUser.id()));
    }

    @PostMapping("/direct")
    public ApiResponse<ConversationView> createDirect(
            @Valid @RequestBody ConversationService.DirectConversationRequest request) {
        return ApiResponse.ok(service.createDirect(currentUser.id(), request));
    }

    @PostMapping("/group")
    public ApiResponse<ConversationView> createGroup(
            @Valid @RequestBody ConversationService.GroupConversationRequest request) {
        return ApiResponse.ok(service.createGroup(currentUser.id(), request));
    }

    @GetMapping("/{conversationId}")
    public ApiResponse<ConversationView> get(@PathVariable Long conversationId) {
        return ApiResponse.ok(service.get(currentUser.id(), conversationId));
    }

    @PostMapping("/{conversationId}/participants")
    public ApiResponse<ConversationView> addParticipants(
            @PathVariable Long conversationId,
            @Valid @RequestBody ConversationService.UsernamesRequest request) {
        return ApiResponse.ok(service.addParticipants(currentUser.id(), conversationId, request));
    }

    @DeleteMapping("/{conversationId}/participants/{userId}")
    public ApiResponse<Void> removeParticipant(@PathVariable Long conversationId, @PathVariable Long userId) {
        service.removeParticipant(currentUser.id(), conversationId, userId);
        return ApiResponse.ok(null);
    }

    @PatchMapping("/{conversationId}/participants/{userId}/role")
    public ApiResponse<ConversationView> changeRole(
            @PathVariable Long conversationId,
            @PathVariable Long userId,
            @Valid @RequestBody ConversationService.RoleRequest request) {
        return ApiResponse.ok(service.changeRole(currentUser.id(), conversationId, userId, request));
    }
}
