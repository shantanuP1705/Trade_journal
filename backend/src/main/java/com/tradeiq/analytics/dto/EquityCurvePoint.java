package com.tradeiq.analytics.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record EquityCurvePoint(
        Instant time,
        BigDecimal equity
) {}
