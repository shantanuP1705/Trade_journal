package com.tradeiq.connector.dto;

import java.time.Instant;

public record SyncConfigResponse(
        Instant cursor,
        Instant replayFrom,
        Instant windowEnd,
        int overlapSeconds,
        Long accountId,
        String accountLogin,
        String server
) {
}
