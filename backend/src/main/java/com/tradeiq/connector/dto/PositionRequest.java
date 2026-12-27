package com.tradeiq.connector.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public record PositionRequest(
        @NotNull @Positive Long ticket,
        @NotNull @Positive Long positionId,
        @NotBlank @Size(max = 32) String symbol,
        @NotBlank @Size(max = 8) String side,
        @NotNull @Positive @Digits(integer = 15, fraction = 4) BigDecimal volume,
        @NotNull @Digits(integer = 13, fraction = 6) BigDecimal priceOpen,
        @NotNull @Digits(integer = 13, fraction = 6) BigDecimal priceCurrent,
        @NotNull @Digits(integer = 15, fraction = 4) BigDecimal profit,
        @NotNull @Digits(integer = 15, fraction = 4) BigDecimal swap,
        @NotNull Instant openedAt,
        @NotNull Instant updatedAt
) {
}
