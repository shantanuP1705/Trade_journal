package com.tradeiq.analytics.calculator;

import com.tradeiq.trade.entity.Trade;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Component
public class WinRateCalculator {
    public BigDecimal calculate(List<Trade> trades) {
        long wins = trades.stream().filter(t -> t.calculateNetProfit().signum() > 0).count();
        long losses = trades.stream().filter(t -> t.calculateNetProfit().signum() < 0).count();
        long decisive = wins + losses;
        return decisive == 0 ? BigDecimal.ZERO :
                BigDecimal.valueOf(wins).divide(BigDecimal.valueOf(decisive), 6, RoundingMode.HALF_UP)
                        .multiply(BigDecimal.valueOf(100)).setScale(4, RoundingMode.HALF_UP);
    }
}
