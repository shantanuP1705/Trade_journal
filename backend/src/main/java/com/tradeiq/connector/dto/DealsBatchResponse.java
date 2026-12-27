package com.tradeiq.connector.dto;

import java.time.Instant;

public record DealsBatchResponse(
        int accepted,
        int duplicates,
        Instant cursor
) {
}
