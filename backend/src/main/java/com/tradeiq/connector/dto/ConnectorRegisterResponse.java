package com.tradeiq.connector.dto;

import java.time.Instant;

public record ConnectorRegisterResponse(
        Long connectionId,
        String token,
        Instant createdAt,
        Long accountId,
        String accountLogin,
        String server
) {
}
