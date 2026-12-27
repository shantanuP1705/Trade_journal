package com.tradeiq.connector.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ConnectorRegisterRequest(
        @NotNull @Positive Long accountId
) {
}
