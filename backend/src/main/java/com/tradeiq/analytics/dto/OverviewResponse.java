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
        BigDecimal averageLoss,
        BigDecimal expectancy,
        BigDecimal maxDrawdown,
        BigDecimal recoveryFactor,
        long longestWinningStreak,
        long longestLosingStreak,
        BigDecimal averageHoldingTimeHours,
        BigDecimal averageMae,
        BigDecimal averageMfe,
        BigDecimal averageRMultiple
) {
    public OverviewResponse(long totalTrades, long winningTrades, long losingTrades,
                            long breakevenTrades, BigDecimal winRate, BigDecimal netProfit,
                            BigDecimal grossProfit, BigDecimal grossLoss, BigDecimal profitFactor,
                            BigDecimal averageWin, BigDecimal averageLoss) {
        this(totalTrades, winningTrades, losingTrades, breakevenTrades, winRate, netProfit,
                grossProfit, grossLoss, profitFactor, averageWin, averageLoss,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, 0, 0,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
