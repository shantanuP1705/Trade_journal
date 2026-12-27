package com.tradeiq.connector.controller;

import com.tradeiq.common.response.ApiResponse;
import com.tradeiq.common.security.UserPrincipal;
import com.tradeiq.connector.dto.AccountSnapshotRequest;
import com.tradeiq.connector.dto.ConnectorRegisterRequest;
import com.tradeiq.connector.dto.ConnectorRegisterResponse;
import com.tradeiq.connector.dto.DealsBatchRequest;
import com.tradeiq.connector.dto.DealsBatchResponse;
import com.tradeiq.connector.dto.HeartbeatRequest;
import com.tradeiq.connector.dto.PositionsSnapshotRequest;
import com.tradeiq.connector.dto.SyncConfigResponse;
import com.tradeiq.connector.service.ConnectorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/connector")
@RequiredArgsConstructor
public class ConnectorController {

    private final ConnectorService connectorService;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<ConnectorRegisterResponse>> register(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ConnectorRegisterRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(connectorService.register(principal.getUserId(), request.accountId())));
    }

    @DeleteMapping("/connections/{connectionId}")
    public ApiResponse<Void> revoke(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long connectionId
    ) {
        connectorService.revoke(principal.getUserId(), connectionId);
        return ApiResponse.ok();
    }

    @PostMapping("/heartbeat")
    public ApiResponse<Void> heartbeat(
            @RequestHeader(value = "X-Connector-Token", required = false) String token,
            @Valid @RequestBody(required = false) HeartbeatRequest request
    ) {
        connectorService.heartbeat(token);
        return ApiResponse.ok();
    }

    @PostMapping("/account-snapshot")
    public ApiResponse<Void> updateAccountSnapshot(
            @RequestHeader(value = "X-Connector-Token", required = false) String token,
            @Valid @RequestBody AccountSnapshotRequest request
    ) {
        connectorService.updateAccountSnapshot(token, request);
        return ApiResponse.ok();
    }

    @PostMapping("/deals/batch")
    public ApiResponse<DealsBatchResponse> ingestDeals(
            @RequestHeader(value = "X-Connector-Token", required = false) String token,
            @Valid @RequestBody DealsBatchRequest request
    ) {
        return ApiResponse.ok(connectorService.ingestDeals(token, request));
    }

    @PutMapping("/positions/snapshot")
    public ApiResponse<Integer> replacePositions(
            @RequestHeader(value = "X-Connector-Token", required = false) String token,
            @Valid @RequestBody PositionsSnapshotRequest request
    ) {
        return ApiResponse.ok(connectorService.replacePositions(token, request));
    }

    @GetMapping("/sync-config")
    public ApiResponse<SyncConfigResponse> getSyncConfig(
            @RequestHeader(value = "X-Connector-Token", required = false) String token
    ) {
        return ApiResponse.ok(connectorService.getSyncConfig(token));
    }
}
