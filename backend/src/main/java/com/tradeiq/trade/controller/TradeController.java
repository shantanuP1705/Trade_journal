package com.tradeiq.trade.controller;

import com.tradeiq.common.response.ApiResponse;
import com.tradeiq.common.response.PagedResponse;
import com.tradeiq.common.security.UserPrincipal;
import com.tradeiq.trade.dto.TradeFilter;
import com.tradeiq.trade.dto.TradeRequest;
import com.tradeiq.trade.dto.TradeResponse;
import com.tradeiq.trade.entity.TradeStatus;
import com.tradeiq.trade.service.TradeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/trades")
@RequiredArgsConstructor
public class TradeController {

    private final TradeService tradeService;

    @GetMapping
    public ApiResponse<PagedResponse<TradeResponse>> listTrades(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) String symbol,
            @RequestParam(required = false) TradeStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        TradeFilter filter = new TradeFilter(accountId, symbol, status, from, to);
        return ApiResponse.ok(tradeService.listTrades(principal.getUserId(), filter, page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<TradeResponse> getTrade(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        return ApiResponse.ok(tradeService.getTrade(principal.getUserId(), id));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<TradeResponse>> createTrade(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody TradeRequest request
    ) {
        TradeResponse created = tradeService.createTrade(principal.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(created));
    }

    @PutMapping("/{id}")
    public ApiResponse<TradeResponse> updateTrade(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody TradeRequest request
    ) {
        return ApiResponse.ok(tradeService.updateTrade(principal.getUserId(), id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteTrade(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        tradeService.deleteTrade(principal.getUserId(), id);
        return ApiResponse.ok();
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportTrades(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) String symbol,
            @RequestParam(required = false) TradeStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        TradeFilter filter = new TradeFilter(accountId, symbol, status, from, to);
        String csv = tradeService.exportCsv(principal.getUserId(), filter);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"tradeiq-trades.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    @PostMapping(value = "/import/csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<List<TradeResponse>>> importCsv(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam Long accountId,
            @RequestParam("file") MultipartFile file
    ) {
        List<TradeResponse> imported = tradeService.importCsv(principal.getUserId(), accountId, file);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(imported));
    }
}
