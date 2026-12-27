package com.tradeiq.connector.dto;

import jakarta.validation.constraints.Size;

public record HeartbeatRequest(
        @Size(max = 64) String connectorVersion
) {
}
