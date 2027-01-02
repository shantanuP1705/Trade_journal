package com.tradeiq.trade.dto;

import com.tradeiq.trade.entity.TradeSide;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public record TradeRequest(
        @NotNull(message = "Trading account is required")
        Long accountId,

        @NotBlank(message = "Symbol is required")
        @Size(max = 32, message = "Symbol must not exceed 32 characters")
        String symbol,

        @NotNull(message = "Trade side is required")
        TradeSide side,

        @NotNull(message = "Volume is required")
        @DecimalMin(value = "0.0", inclusive = false, message = "Volume must be positive")
        BigDecimal volume,

        @NotNull(message = "Entry price is required")
        @DecimalMin(value = "0.0", inclusive = false, message = "Entry price must be positive")
        BigDecimal entryPrice,

        @DecimalMin(value = "0.0", inclusive = false, message = "Exit price must be positive")
        BigDecimal exitPrice,

        @NotNull(message = "Entry time is required")
        Instant entryTime,

        Instant exitTime,

        BigDecimal profit,

        @DecimalMin(value = "0.0", inclusive = true, message = "Commission cannot be negative")
        BigDecimal commission,

        BigDecimal swap,

        @Size(max = 2000, message = "Notes must not exceed 2000 characters")
        String notes,

        @Size(max = 100, message = "Strategy must not exceed 100 characters")
        String strategy,

        BigDecimal mae,
        BigDecimal mfe,
        BigDecimal rMultiple
) {
}
