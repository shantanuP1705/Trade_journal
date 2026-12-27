package com.tradeiq.user.controller;

import com.tradeiq.common.response.ApiResponse;
import com.tradeiq.common.security.UserPrincipal;
import com.tradeiq.user.dto.UserResponse;
import com.tradeiq.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    public ApiResponse<UserResponse> getMe(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(userService.getCurrentUser(principal.getUserId()));
    }
}
