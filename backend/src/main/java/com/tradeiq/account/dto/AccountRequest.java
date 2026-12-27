package com.tradeiq.account.dto;

import com.tradeiq.account.entity.AccountPlatform;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record AccountRequest(
        @NotNull(message = "Platform is required")
        AccountPlatform platform,

        @NotBlank(message = "Broker is required")
        @Size(max = 120, message = "Broker must not exceed 120 characters")
        String broker,

        @NotBlank(message = "Account login is required")
        @Size(max = 64, message = "Account login must not exceed 64 characters")
        String accountLogin,

        @NotBlank(message = "Server is required")
        @Size(max = 120, message = "Server must not exceed 120 characters")
        String server,

        @NotBlank(message = "Currency is required")
        @Pattern(regexp = "^[A-Za-z]{3,16}$", message = "Currency must be 3 to 16 letters (e.g. USD)")
        String currency,

        @DecimalMin(value = "0.0", inclusive = true, message = "Initial balance cannot be negative")
        BigDecimal initialBalance
) {
}
