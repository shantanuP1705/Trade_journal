package com.tradeiq.analytics.service;

import com.tradeiq.analytics.dto.AdvancedAnalyticsResponse;
import com.tradeiq.analytics.dto.AnalyticsBreakdownResponse;
import com.tradeiq.trade.entity.Trade;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class BreakdownAnalytics {
    private BreakdownAnalytics() {}

    static List<AnalyticsBreakdownResponse> group(Map<String, List<Trade>> grouped,
                                                   TradeAnalyticsService analyticsService) {
        List<AnalyticsBreakdownResponse> result = new ArrayList<>();
        for (Map.Entry<String, List<Trade>> entry : grouped.entrySet()) {
            List<Trade> trades = entry.getValue();
            long wins = trades.stream().filter(t -> t.calculateNetProfit().signum() > 0).count();
            long losses = trades.stream().filter(t -> t.calculateNetProfit().signum() < 0).count();
            long breakeven = trades.stream().filter(t -> t.calculateNetProfit().signum() == 0).count();
            BigDecimal net = trades.stream().map(Trade::calculateNetProfit)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            AdvancedAnalyticsResponse advanced = analyticsService.calculateAdvanced(trades, net);
            result.add(new AnalyticsBreakdownResponse(entry.getKey(), trades.size(),
                    wins, losses, breakeven, advanced.winRate(), net,
                    advanced.profitFactor(), advanced.expectancy(), advanced.maxDrawdown(),
                    advanced.averageHoldingTimeHours()));
        }
        return result;
    }
}
