package com.tradeiq.trade.dto;

import com.tradeiq.trade.entity.TradeStatus;

import java.time.LocalDate;

public record TradeFilter(
        Long accountId,
        String symbol,
        TradeStatus status,
        LocalDate from,
        LocalDate to
) {
}
