package com.tradeiq.analytics.service;

import com.tradeiq.analytics.dto.DailyPnlPoint;
import com.tradeiq.analytics.entity.DailyMetric;
import com.tradeiq.analytics.repository.DailyMetricRepository;
import com.tradeiq.account.entity.TradingAccount;
import com.tradeiq.trade.dto.TradeFilter;
import com.tradeiq.trade.entity.Trade;
import com.tradeiq.trade.repository.TradeRepository;
import com.tradeiq.trade.repository.TradeSpecifications;
import com.tradeiq.user.entity.User;
import com.tradeiq.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class DailyMetricsService {
    private final TradeRepository tradeRepository;
    private final DailyMetricRepository dailyMetricRepository;
    private final UserRepository userRepository;

    @Transactional
    public void refresh(Long userId, TradeFilter filter) {
        Optional<User> user = userRepository.findById(userId);
        if (user.isEmpty()) return;
        List<Trade> trades = tradeRepository.findAll(
                TradeSpecifications.closedForAnalytics(userId, filter),
                Sort.by(Sort.Order.asc("exitTime"), Sort.Order.asc("id")));
        Map<LocalDate, BigDecimal[]> pnlByDate = new TreeMap<>();
        Map<LocalDate, Integer[]> countsByDate = new TreeMap<>();
        for (Trade trade : trades) {
            LocalDate date = trade.getExitTime().atZone(ZoneOffset.UTC).toLocalDate();
            BigDecimal[] pnl = pnlByDate.computeIfAbsent(date,
                    d -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            pnl[0] = pnl[0].add(trade.calculateNetProfit());
            if (trade.calculateNetProfit().signum() > 0) pnl[1] = pnl[1].add(trade.calculateNetProfit());
            if (trade.calculateNetProfit().signum() < 0) pnl[2] = pnl[2].add(trade.calculateNetProfit().abs());
            Integer[] counts = countsByDate.computeIfAbsent(date, d -> new Integer[]{0, 0, 0, 0});
            counts[0]++;
            int sign = trade.calculateNetProfit().signum();
            if (sign > 0) counts[1]++;
            else if (sign < 0) counts[2]++;
            else counts[3]++;
        }
        for (LocalDate date : pnlByDate.keySet()) {
            BigDecimal[] pnl = pnlByDate.get(date);
            Integer[] counts = countsByDate.get(date);
            DailyMetric metric = dailyMetricRepository
                    .findByUserIdAndAccountIsNullAndMetricDate(userId, date)
                    .orElseGet(DailyMetric::new);
            metric.setUser(user.get());
            metric.setMetricDate(date);
            metric.setTradeCount(counts[0]);
            metric.setWinningTrades(counts[1]);
            metric.setLosingTrades(counts[2]);
            metric.setBreakevenTrades(counts[3]);
            metric.setNetProfit(pnl[0]);
            metric.setGrossProfit(pnl[1]);
            metric.setGrossLoss(pnl[2]);
            metric.setEquity(pnl[0]);
            dailyMetricRepository.save(metric);
        }
    }

    @Transactional(readOnly = true)
    public List<DailyMetric> list(Long userId, LocalDate from, LocalDate to) {
        if (from == null) from = LocalDate.ofEpochDay(0);
        if (to == null) to = LocalDate.now(ZoneOffset.UTC);
        return dailyMetricRepository.findByUserIdAndMetricDateBetweenOrderByMetricDateAsc(userId, from, to);
    }
}
