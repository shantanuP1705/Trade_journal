package com.tradeiq.connector.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PositionsSnapshotRequest(
        @NotNull @Size(max = 1000) List<@Valid PositionRequest> positions
) {
}
