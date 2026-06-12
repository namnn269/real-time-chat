package com.namnn.myrealtimechat.notification;

import com.namnn.myrealtimechat.auth.CurrentUser;
import com.namnn.myrealtimechat.common.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/push")
@RequiredArgsConstructor
public class PushController {
    private final PushSubscriptionService service;
    private final CurrentUser currentUser;

    @GetMapping("/config")
    public ApiResponse<PushSubscriptionService.PushConfiguration> configuration() {
        return ApiResponse.ok(service.configuration());
    }

    @PostMapping("/subscriptions")
    public ApiResponse<Void> subscribe(
            @Valid @RequestBody PushSubscriptionService.PushSubscriptionRequest request
    ) {
        service.save(currentUser.id(), request);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/subscriptions")
    public ApiResponse<Void> unsubscribe(
            @Valid @RequestBody PushSubscriptionService.DeletePushSubscriptionRequest request
    ) {
        service.delete(currentUser.id(), request);
        return ApiResponse.ok(null);
    }
}
