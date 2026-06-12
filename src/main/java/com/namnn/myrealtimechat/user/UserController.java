package com.namnn.myrealtimechat.user;

import com.namnn.myrealtimechat.common.ApiResponse;
import com.namnn.myrealtimechat.realtime.PresenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {
    private final UserRepository userRepository;
    private final PresenceService presenceService;

    @GetMapping("/{userId}/presence")
    public ApiResponse<PresenceService.PresenceView> presence(@PathVariable Long userId) {
        if (!userRepository.existsById(userId)) {
            throw com.namnn.myrealtimechat.common.ApiException.notFound("User not found");
        }
        return ApiResponse.ok(presenceService.get(userId));
    }
}
