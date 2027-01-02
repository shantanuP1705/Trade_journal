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

import java.time.ZoneOffset;
import java.util.*;

@Service
@RequiredArgsConstructor
public class SessionAnalyticsService {
    private final TradeRepository tradeRepository;
    private final TradeAnalyticsService analyticsService;

    @Transactional(readOnly = true)
    public List<AnalyticsBreakdownResponse> analyze(Long userId, TradeFilter filter) {
        List<Trade> trades = tradeRepository.findAll(
                TradeSpecifications.closedForAnalytics(userId, filter),
                Sort.by(Sort.Order.asc("entryTime"), Sort.Order.asc("id")));
        Map<String, List<Trade>> grouped = new LinkedHashMap<>();
        for (Trade trade : trades) {
            if (trade.getEntryTime() == null) continue;
            int hour = trade.getEntryTime().atZone(ZoneOffset.UTC).getHour();
            String session = hour >= 7 && hour < 16 ? "LONDON_US_OVERLAP" :
                    hour >= 16 && hour < 21 ? "NEW_YORK" :
                    hour >= 21 || hour < 7 ? "ASIA" : "OTHER";
            grouped.computeIfAbsent(session, k -> new ArrayList<>()).add(trade);
        }
        return BreakdownAnalytics.group(grouped, analyticsService);
    }
}
