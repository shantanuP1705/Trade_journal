package com.tradeiq.connector.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record AccountSnapshotRequest(
        @NotBlank @Size(max = 64) String accountLogin,
        @NotBlank @Size(max = 120) String server,
        @NotNull @Digits(integer = 15, fraction = 4) BigDecimal balance,
        @NotNull @Digits(integer = 15, fraction = 4) BigDecimal equity,
        @NotBlank @Size(max = 16) String currency
) {
}
