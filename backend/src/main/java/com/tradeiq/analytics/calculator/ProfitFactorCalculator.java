package com.tradeiq.analytics.calculator;

import com.tradeiq.trade.entity.Trade;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Component
public class ProfitFactorCalculator {
    public BigDecimal calculate(List<Trade> trades) {
        BigDecimal grossProfit = BigDecimal.ZERO;
        BigDecimal grossLoss = BigDecimal.ZERO;
        for (Trade trade : trades) {
            BigDecimal net = trade.calculateNetProfit();
            if (net.signum() > 0) grossProfit = grossProfit.add(net);
            if (net.signum() < 0) grossLoss = grossLoss.add(net.abs());
        }
        return grossLoss.signum() == 0 ? BigDecimal.ZERO :
                grossProfit.divide(grossLoss, 4, RoundingMode.HALF_UP);
    }
}
