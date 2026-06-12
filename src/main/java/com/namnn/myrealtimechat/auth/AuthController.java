package com.namnn.myrealtimechat.auth;

import com.namnn.myrealtimechat.common.ApiResponse;
import com.namnn.myrealtimechat.user.UserView;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final DeviceSessionService deviceSessionService;
    private final CurrentUser currentUser;

    @PostMapping("/api/auth/register")
    public ApiResponse<AuthService.AuthResponse> register(
            @Valid @RequestBody AuthService.AuthRequest request,
            HttpServletRequest httpRequest
    ) {
        return ApiResponse.ok(authService.register(request, deviceInfo(
                request.deviceName(), httpRequest)));
    }

    @PostMapping("/api/auth/login")
    public ApiResponse<AuthService.AuthResponse> login(
            @Valid @RequestBody AuthService.AuthRequest request,
            HttpServletRequest httpRequest
    ) {
        return ApiResponse.ok(authService.login(request, deviceInfo(
                request.deviceName(), httpRequest)));
    }

    @PostMapping("/api/auth/refresh")
    public ApiResponse<AuthService.AuthResponse> refresh(
            @Valid @RequestBody AuthService.RefreshRequest request,
            HttpServletRequest httpRequest
    ) {
        return ApiResponse.ok(authService.refresh(request, deviceInfo(
                request.deviceName(), httpRequest)));
    }

    @PostMapping("/api/auth/logout")
    public ApiResponse<Void> logout(@Valid @RequestBody AuthService.RefreshRequest request) {
        authService.logout(request);
        return ApiResponse.ok(null);
    }

    @GetMapping("/api/auth/sessions")
    public ApiResponse<List<DeviceSessionService.DeviceSessionView>> sessions() {
        return ApiResponse.ok(deviceSessionService.list(currentUser.id()));
    }

    @DeleteMapping("/api/auth/sessions/{sessionId}")
    public ApiResponse<Void> revokeSession(@PathVariable Long sessionId) {
        deviceSessionService.revoke(currentUser.id(), sessionId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/api/me")
    public ApiResponse<UserView> me() {
        return ApiResponse.ok(authService.me(currentUser.id()));
    }

    private DeviceSessionService.DeviceInfo deviceInfo(
            String deviceName,
            HttpServletRequest request
    ) {
        String forwarded = request.getHeader("X-Forwarded-For");
        String ipAddress = forwarded == null || forwarded.isBlank()
                ? request.getRemoteAddr()
                : forwarded.split(",")[0].trim();
        return new DeviceSessionService.DeviceInfo(
                deviceName,
                request.getHeader("User-Agent"),
                ipAddress
        );
    }
}
