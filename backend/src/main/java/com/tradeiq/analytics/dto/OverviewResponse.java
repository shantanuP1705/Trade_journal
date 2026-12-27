package com.tradeiq.analytics.dto;

import java.math.BigDecimal;

public record OverviewResponse(
        long totalTrades,
        long winningTrades,
        long losingTrades,
        long breakevenTrades,
        BigDecimal winRate,
        BigDecimal netProfit,
        BigDecimal grossProfit,
        BigDecimal grossLoss,
        BigDecimal profitFactor,
        BigDecimal averageWin,
        BigDecimal averageLoss
) {}
