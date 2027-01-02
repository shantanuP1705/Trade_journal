package com.tradeiq.analytics.dto;

import java.math.BigDecimal;

public record AdvancedAnalyticsResponse(
        BigDecimal expectancy,
        BigDecimal maxDrawdown,
        BigDecimal recoveryFactor,
        long longestWinningStreak,
        long longestLosingStreak,
        long currentWinningStreak,
        long currentLosingStreak,
        BigDecimal averageHoldingTimeHours,
        BigDecimal averageMae,
        BigDecimal averageMfe,
        BigDecimal averageRMultiple,
        BigDecimal winRate,
        BigDecimal profitFactor
) {}
