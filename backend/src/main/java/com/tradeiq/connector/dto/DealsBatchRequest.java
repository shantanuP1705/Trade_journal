package com.tradeiq.connector.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public record DealsBatchRequest(
        @NotNull Instant windowEnd,
        @NotNull @Size(max = 1000) List<@Valid DealRequest> deals
) {
}
