package com.tradeiq.analytics.service;

import com.tradeiq.analytics.dto.DailyPnlPoint;
import com.tradeiq.analytics.dto.EquityCurvePoint;
import com.tradeiq.analytics.dto.OverviewResponse;
import com.tradeiq.analytics.dto.AdvancedAnalyticsResponse;
import com.tradeiq.analytics.calculator.DrawdownCalculator;
import com.tradeiq.analytics.calculator.ProfitFactorCalculator;
import com.tradeiq.analytics.calculator.WinRateCalculator;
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
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;

@Service
@RequiredArgsConstructor
public class TradeAnalyticsService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int SCALE = 4;

    private final TradeRepository tradeRepository;
    private final DrawdownCalculator drawdownCalculator;
    private final WinRateCalculator winRateCalculator;
    private final ProfitFactorCalculator profitFactorCalculator;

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

        AdvancedAnalyticsResponse advanced = calculateAdvanced(trades, netProfit);
        return new OverviewResponse(total, winning, losing, breakeven, winRate,
                netProfit, grossProfit, grossLoss, profitFactor, averageWin, averageLoss,
                advanced.expectancy(), advanced.maxDrawdown(), advanced.recoveryFactor(),
                advanced.longestWinningStreak(), advanced.longestLosingStreak(),
                advanced.averageHoldingTimeHours(), advanced.averageMae(), advanced.averageMfe(),
                advanced.averageRMultiple());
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

    @Transactional(readOnly = true)
    public AdvancedAnalyticsResponse getAdvanced(Long userId, TradeFilter filter) {
        List<Trade> trades = closedTrades(userId, filter);
        BigDecimal netProfit = trades.stream().map(Trade::calculateNetProfit)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return calculateAdvanced(trades, netProfit);
    }

    public AdvancedAnalyticsResponse calculateAdvanced(List<Trade> trades, BigDecimal netProfit) {
        List<Trade> sorted = trades.stream()
                .sorted(Comparator.comparing(Trade::getExitTime,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(t -> t.getId() == null ? 0L : t.getId()))
                .toList();

        long winning = sorted.stream().filter(t -> t.calculateNetProfit().signum() > 0).count();
        long losing = sorted.stream().filter(t -> t.calculateNetProfit().signum() < 0).count();
        long decisive = winning + losing;
        BigDecimal winRate = winRateCalculator.calculate(sorted);
        BigDecimal averageWin = winning == 0 ? BigDecimal.ZERO :
                sorted.stream().map(Trade::calculateNetProfit).filter(p -> p.signum() > 0)
                        .reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(winning), SCALE, RoundingMode.HALF_UP);
        BigDecimal averageLoss = losing == 0 ? BigDecimal.ZERO :
                sorted.stream().map(Trade::calculateNetProfit).filter(p -> p.signum() < 0)
                        .map(BigDecimal::abs).reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(losing), SCALE, RoundingMode.HALF_UP);
        BigDecimal lossRate = decisive == 0 ? BigDecimal.ZERO :
                BigDecimal.valueOf(losing).divide(BigDecimal.valueOf(decisive), SCALE, RoundingMode.HALF_UP);
        BigDecimal winProbability = decisive == 0 ? BigDecimal.ZERO :
                BigDecimal.valueOf(winning).divide(BigDecimal.valueOf(decisive), SCALE, RoundingMode.HALF_UP);
        BigDecimal expectancy = winProbability.multiply(averageWin)
                .subtract(lossRate.multiply(averageLoss)).setScale(SCALE, RoundingMode.HALF_UP);

        long longestWin = 0, longestLoss = 0, currentWin = 0, currentLoss = 0;
        for (Trade trade : sorted) {
            int sign = trade.calculateNetProfit().signum();
            if (sign > 0) {
                currentWin++;
                currentLoss = 0;
                longestWin = Math.max(longestWin, currentWin);
            } else if (sign < 0) {
                currentLoss++;
                currentWin = 0;
                longestLoss = Math.max(longestLoss, currentLoss);
            } else {
                currentWin = 0;
                currentLoss = 0;
            }
        }

        BigDecimal avgHolding = averageDurationHours(sorted);
        BigDecimal avgMae = averageOptional(sorted, Trade::getMae);
        BigDecimal avgMfe = averageOptional(sorted, Trade::getMfe);
        BigDecimal avgR = averageOptional(sorted, Trade::getRMultiple);
        BigDecimal maxDrawdown = drawdownCalculator.calculateMaxDrawdown(sorted);

        return new AdvancedAnalyticsResponse(
                expectancy, maxDrawdown,
                drawdownCalculator.calculateRecoveryFactor(sorted, netProfit),
                longestWin, longestLoss, currentWin, currentLoss,
                avgHolding, avgMae, avgMfe, avgR, winRate,
                profitFactorCalculator.calculate(sorted));
    }

    private BigDecimal averageDurationHours(List<Trade> trades) {
        if (trades.isEmpty()) return BigDecimal.ZERO;
        long seconds = 0;
        int count = 0;
        for (Trade trade : trades) {
            if (trade.getEntryTime() != null && trade.getExitTime() != null) {
                seconds += Duration.between(trade.getEntryTime(), trade.getExitTime()).getSeconds();
                count++;
            }
        }
        if (count == 0) return BigDecimal.ZERO;
        return BigDecimal.valueOf(seconds)
                .divide(BigDecimal.valueOf(count * 3600L), SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal averageOptional(List<Trade> trades, java.util.function.Function<Trade, BigDecimal> accessor) {
        List<BigDecimal> values = trades.stream().map(accessor)
                .filter(value -> value != null).toList();
        if (values.isEmpty()) return BigDecimal.ZERO;
        return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(values.size()), SCALE, RoundingMode.HALF_UP);
    }

    private List<Trade> closedTrades(Long userId, TradeFilter filter) {
        return tradeRepository.findAll(
                TradeSpecifications.closedForAnalytics(userId, filter),
                Sort.by(Sort.Order.asc("exitTime"), Sort.Order.asc("id"))
        );
    }
}
