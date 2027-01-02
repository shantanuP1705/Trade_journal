package com.tradeiq.analytics.calculator;

import com.tradeiq.trade.entity.Trade;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;

@Component
public class DrawdownCalculator {
    public BigDecimal calculateMaxDrawdown(List<Trade> trades) {
        BigDecimal running = BigDecimal.ZERO;
        BigDecimal peak = BigDecimal.ZERO;
        BigDecimal maxDrawdown = BigDecimal.ZERO;
        for (Trade trade : sorted(trades)) {
            running = running.add(trade.calculateNetProfit());
            peak = peak.max(running);
            maxDrawdown = maxDrawdown.max(peak.subtract(running));
        }
        return maxDrawdown.setScale(4, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateRecoveryFactor(List<Trade> trades, BigDecimal netProfit) {
        BigDecimal maxDrawdown = calculateMaxDrawdown(trades);
        if (maxDrawdown.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return netProfit.divide(maxDrawdown, 4, RoundingMode.HALF_UP);
    }

    private List<Trade> sorted(List<Trade> trades) {
        return trades.stream().sorted(Comparator.comparing(Trade::getExitTime,
                Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(
                t -> t.getId() == null ? 0L : t.getId())).toList();
    }
}
