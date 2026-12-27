package com.tradeiq.analytics.controller;

import com.tradeiq.analytics.dto.DailyPnlPoint;
import com.tradeiq.analytics.dto.EquityCurvePoint;
import com.tradeiq.analytics.dto.OverviewResponse;
import com.tradeiq.analytics.service.TradeAnalyticsService;
import com.tradeiq.common.response.ApiResponse;
import com.tradeiq.common.security.UserPrincipal;
import com.tradeiq.trade.dto.TradeFilter;
import com.tradeiq.trade.entity.TradeStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final TradeAnalyticsService analyticsService;

    @GetMapping("/overview")
    public ApiResponse<OverviewResponse> overview(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) String symbol,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        TradeFilter filter = new TradeFilter(accountId, symbol, TradeStatus.CLOSED, from, to);
        return ApiResponse.ok(analyticsService.getOverview(principal.getUserId(), filter));
    }

    @GetMapping("/equity-curve")
    public ApiResponse<List<EquityCurvePoint>> equityCurve(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        TradeFilter filter = new TradeFilter(accountId, null, TradeStatus.CLOSED, from, to);
        return ApiResponse.ok(analyticsService.getEquityCurve(principal.getUserId(), filter));
    }

    @GetMapping("/daily-pnl")
    public ApiResponse<List<DailyPnlPoint>> dailyPnl(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        TradeFilter filter = new TradeFilter(accountId, null, TradeStatus.CLOSED, from, to);
        return ApiResponse.ok(analyticsService.getDailyPnl(principal.getUserId(), filter));
    }
}
