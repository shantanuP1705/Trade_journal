package com.tradeiq.analytics.calculator;

import com.tradeiq.analytics.dto.EquityCurvePoint;
import com.tradeiq.trade.entity.Trade;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Component
public class EquityCurveCalculator {
    public List<EquityCurvePoint> calculate(List<Trade> trades) {
        List<Trade> sorted = trades.stream()
                .sorted(Comparator.comparing(Trade::getExitTime,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(t -> t.getId() == null ? 0L : t.getId()))
                .toList();
        List<EquityCurvePoint> points = new ArrayList<>(sorted.size() + 1);
        Instant start = sorted.isEmpty() ? Instant.now() : sorted.get(0).getExitTime();
        points.add(new EquityCurvePoint(start, BigDecimal.ZERO));
        BigDecimal running = BigDecimal.ZERO;
        for (Trade trade : sorted) {
            running = running.add(trade.calculateNetProfit());
            points.add(new EquityCurvePoint(trade.getExitTime(),
                    running.setScale(4, RoundingMode.HALF_UP)));
        }
        return points;
    }
}
