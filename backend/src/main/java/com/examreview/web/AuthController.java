package com.examreview.web;

import com.examreview.api.ApiViews.TokenView;
import com.examreview.api.ApiViews.UserView;
import com.examreview.common.ApiResponse;
import com.examreview.security.AuthHolder;
import com.examreview.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    public record RegisterRequest(@NotBlank String username, @NotBlank String password, String timezone) {}
    public record LoginRequest(@NotBlank String username, @NotBlank String password) {}
    public record RefreshRequest(@NotBlank String refreshToken) {}
    public record LogoutRequest(String refreshToken) {}
    public record PasswordRequest(@NotBlank String oldPassword, @NotBlank String newPassword) {}

    @PostMapping("/register")
    public ApiResponse<TokenView> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.ok(authService.register(request.username(), request.password(), request.timezone()));
    }

    @PostMapping("/login")
    public ApiResponse<TokenView> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request.username(), request.password()));
    }

    @PostMapping("/refresh")
    public ApiResponse<TokenView> refresh(@Valid @RequestBody RefreshRequest request) {
        return ApiResponse.ok(authService.refresh(request.refreshToken()));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@RequestBody(required = false) LogoutRequest request, HttpServletRequest http) {
        authService.logout(http.getHeader("Authorization"), request == null ? null : request.refreshToken());
        return ApiResponse.ok(null);
    }

    @PostMapping("/change-password")
    public ApiResponse<TokenView> changePassword(@Valid @RequestBody PasswordRequest request, HttpServletRequest http) {
        return ApiResponse.ok(authService.changePassword(AuthHolder.require().id(), request.oldPassword(), request.newPassword(), http.getHeader("Authorization")));
    }

    @GetMapping("/me")
    public ApiResponse<UserView> me() {
        return ApiResponse.ok(authService.me(AuthHolder.require().id()));
    }
}
