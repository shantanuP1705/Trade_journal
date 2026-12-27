package com.tradeiq.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GoogleLoginRequest(
        @NotBlank(message = "Firebase ID token is required")
        @Size(max = 8192, message = "Firebase ID token is too long")
        String idToken
) {
}
