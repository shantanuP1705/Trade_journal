package com.tradeiq.analytics.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DailyPnlPoint(
        LocalDate date,
        BigDecimal pnl,
        long tradeCount
) {}
