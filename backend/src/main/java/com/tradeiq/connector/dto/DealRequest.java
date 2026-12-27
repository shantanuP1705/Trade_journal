package com.tradeiq.connector.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public record DealRequest(
        @NotNull @Positive Long ticket,
        @NotNull @Positive Long orderTicket,
        @NotNull @Positive Long positionId,
        @NotBlank @Size(max = 32) String symbol,
        @NotBlank @Size(max = 8) String side,
        @NotBlank @Size(max = 12) String entryType,
        @NotNull @Positive @Digits(integer = 15, fraction = 4) BigDecimal volume,
        @NotNull @Digits(integer = 13, fraction = 6) BigDecimal price,
        @NotNull Instant dealTime,
        @NotNull BigDecimal profit,
        @NotNull BigDecimal commission,
        @NotNull BigDecimal swap,
        @Size(max = 512) String comment
) {
}
