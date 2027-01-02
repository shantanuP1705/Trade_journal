package com.tradeiq.analytics.dto;

import java.math.BigDecimal;

public record AnalyticsBreakdownResponse(
        String key,
        long totalTrades,
        long winningTrades,
        long losingTrades,
        long breakevenTrades,
        BigDecimal winRate,
        BigDecimal netProfit,
        BigDecimal profitFactor,
        BigDecimal expectancy,
        BigDecimal maxDrawdown,
        BigDecimal averageHoldingTimeHours
) {}
