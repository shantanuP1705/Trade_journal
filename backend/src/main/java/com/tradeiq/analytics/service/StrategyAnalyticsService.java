package com.tradeiq.analytics.service;

import com.tradeiq.analytics.dto.AnalyticsBreakdownResponse;
import com.tradeiq.trade.dto.TradeFilter;
import com.tradeiq.trade.entity.Trade;
import com.tradeiq.trade.repository.TradeRepository;
import com.tradeiq.trade.repository.TradeSpecifications;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class StrategyAnalyticsService {
    private final TradeRepository tradeRepository;
    private final TradeAnalyticsService analyticsService;

    @Transactional(readOnly = true)
    public List<AnalyticsBreakdownResponse> analyze(Long userId, TradeFilter filter) {
        List<Trade> trades = tradeRepository.findAll(
                TradeSpecifications.closedForAnalytics(userId, filter),
                Sort.by(Sort.Order.asc("entryTime"), Sort.Order.asc("id")));
        Map<String, List<Trade>> grouped = new TreeMap<>();
        for (Trade trade : trades) {
            String key = trade.getStrategy() == null ? "UNASSIGNED" : trade.getStrategy().getName();
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(trade);
        }
        return BreakdownAnalytics.group(grouped, analyticsService);
    }
}
