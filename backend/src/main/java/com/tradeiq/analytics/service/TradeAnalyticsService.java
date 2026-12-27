package com.tradeiq.analytics.service;

import com.tradeiq.analytics.dto.DailyPnlPoint;
import com.tradeiq.analytics.dto.EquityCurvePoint;
import com.tradeiq.analytics.dto.OverviewResponse;
import com.tradeiq.trade.dto.TradeFilter;
import com.tradeiq.trade.entity.Trade;
import com.tradeiq.trade.repository.TradeRepository;
import com.tradeiq.trade.repository.TradeSpecifications;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class TradeAnalyticsService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int SCALE = 4;

    private final TradeRepository tradeRepository;

    @Transactional(readOnly = true)
    public OverviewResponse getOverview(Long userId, TradeFilter filter) {
        List<Trade> trades = closedTrades(userId, filter);

        long winning = 0, losing = 0, breakeven = 0;
        BigDecimal grossProfit = BigDecimal.ZERO;
        BigDecimal grossLoss = BigDecimal.ZERO;

        for (Trade t : trades) {
            BigDecimal net = t.calculateNetProfit();
            int cmp = net.compareTo(BigDecimal.ZERO);
            if (cmp > 0) {
                winning++;
                grossProfit = grossProfit.add(net);
            } else if (cmp < 0) {
                losing++;
                grossLoss = grossLoss.add(net.abs());
            } else {
                breakeven++;
            }
        }

        long total = trades.size();
        // Win rate excludes breakeven trades per documented policy
        long decisive = winning + losing;
        BigDecimal winRate = decisive == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(winning)
                        .divide(BigDecimal.valueOf(decisive), SCALE, RoundingMode.HALF_UP)
                        .multiply(HUNDRED);

        BigDecimal netProfit = grossProfit.subtract(grossLoss);

        BigDecimal profitFactor = grossLoss.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO
                : grossProfit.divide(grossLoss, SCALE, RoundingMode.HALF_UP);

        BigDecimal averageWin = winning == 0 ? BigDecimal.ZERO
                : grossProfit.divide(BigDecimal.valueOf(winning), SCALE, RoundingMode.HALF_UP);

        BigDecimal averageLoss = losing == 0 ? BigDecimal.ZERO
                : grossLoss.divide(BigDecimal.valueOf(losing), SCALE, RoundingMode.HALF_UP);

        return new OverviewResponse(total, winning, losing, breakeven, winRate,
                netProfit, grossProfit, grossLoss, profitFactor, averageWin, averageLoss);
    }

    @Transactional(readOnly = true)
    public List<EquityCurvePoint> getEquityCurve(Long userId, TradeFilter filter) {
        List<Trade> trades = closedTrades(userId, filter);
        List<EquityCurvePoint> points = new ArrayList<>(trades.size() + 1);
        BigDecimal running = BigDecimal.ZERO;
        points.add(new EquityCurvePoint(
                trades.isEmpty() ? java.time.Instant.now() : trades.get(0).getExitTime(),
                BigDecimal.ZERO));
        for (Trade t : trades) {
            running = running.add(t.calculateNetProfit());
            points.add(new EquityCurvePoint(t.getExitTime(), running.setScale(SCALE, RoundingMode.HALF_UP)));
        }
        return points;
    }

    @Transactional(readOnly = true)
    public List<DailyPnlPoint> getDailyPnl(Long userId, TradeFilter filter) {
        List<Trade> trades = closedTrades(userId, filter);
        Map<java.time.LocalDate, BigDecimal[]> map = new TreeMap<>();
        for (Trade t : trades) {
            java.time.LocalDate date = t.getExitTime().atZone(ZoneOffset.UTC).toLocalDate();
            map.computeIfAbsent(date, d -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            map.get(date)[0] = map.get(date)[0].add(t.calculateNetProfit());
            map.get(date)[1] = map.get(date)[1].add(BigDecimal.ONE);
        }
        List<DailyPnlPoint> result = new ArrayList<>(map.size());
        map.forEach((date, arr) ->
                result.add(new DailyPnlPoint(date, arr[0].setScale(SCALE, RoundingMode.HALF_UP), arr[1].longValue())));
        return result;
    }

    private List<Trade> closedTrades(Long userId, TradeFilter filter) {
        return tradeRepository.findAll(
                TradeSpecifications.closedForAnalytics(userId, filter),
                Sort.by(Sort.Order.asc("exitTime"), Sort.Order.asc("id"))
        );
    }
}
