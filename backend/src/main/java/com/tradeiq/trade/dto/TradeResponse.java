package com.tradeiq.trade.dto;

import com.tradeiq.trade.entity.TradeSide;
import com.tradeiq.trade.entity.TradeSource;
import com.tradeiq.trade.entity.TradeStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record TradeResponse(
        Long id,
        Long accountId,
        String accountLabel,
        String symbol,
        TradeSide side,
        TradeStatus status,
        TradeSource source,
        BigDecimal volume,
        BigDecimal entryPrice,
        BigDecimal exitPrice,
        Instant entryTime,
        Instant exitTime,
        BigDecimal profit,
        BigDecimal commission,
        BigDecimal swap,
        BigDecimal netProfit,
        String notes,
        String strategy,
        BigDecimal mae,
        BigDecimal mfe,
        BigDecimal rMultiple,
        Instant createdAt,
        Instant updatedAt
) {
}
