package com.tradeiq.analytics.controller;

import com.tradeiq.analytics.dto.DailyPnlPoint;
import com.tradeiq.analytics.dto.EquityCurvePoint;
import com.tradeiq.analytics.dto.OverviewResponse;
import com.tradeiq.analytics.dto.AdvancedAnalyticsResponse;
import com.tradeiq.analytics.dto.AnalyticsBreakdownResponse;
import com.tradeiq.analytics.service.SessionAnalyticsService;
import com.tradeiq.analytics.service.SymbolAnalyticsService;
import com.tradeiq.analytics.service.StrategyAnalyticsService;
import com.tradeiq.analytics.service.DailyMetricsService;
import com.tradeiq.analytics.entity.DailyMetric;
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
    private final SessionAnalyticsService sessionAnalyticsService;
    private final SymbolAnalyticsService symbolAnalyticsService;
    private final StrategyAnalyticsService strategyAnalyticsService;
    private final DailyMetricsService dailyMetricsService;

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

    @GetMapping("/advanced")
    public ApiResponse<AdvancedAnalyticsResponse> advanced(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) String symbol,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        TradeFilter filter = new TradeFilter(accountId, symbol, TradeStatus.CLOSED, from, to);
        return ApiResponse.ok(analyticsService.getAdvanced(principal.getUserId(), filter));
    }

    @GetMapping("/sessions")
    public ApiResponse<List<AnalyticsBreakdownResponse>> sessions(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        TradeFilter filter = new TradeFilter(accountId, null, TradeStatus.CLOSED, from, to);
        return ApiResponse.ok(sessionAnalyticsService.analyze(principal.getUserId(), filter));
    }

    @GetMapping("/symbols")
    public ApiResponse<List<AnalyticsBreakdownResponse>> symbols(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        TradeFilter filter = new TradeFilter(accountId, null, TradeStatus.CLOSED, from, to);
        return ApiResponse.ok(symbolAnalyticsService.analyze(principal.getUserId(), filter));
    }

    @GetMapping("/strategies")
    public ApiResponse<List<AnalyticsBreakdownResponse>> strategies(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        TradeFilter filter = new TradeFilter(accountId, null, TradeStatus.CLOSED, from, to);
        return ApiResponse.ok(strategyAnalyticsService.analyze(principal.getUserId(), filter));
    }

    @GetMapping("/daily-metrics")
    public ApiResponse<List<DailyMetric>> dailyMetrics(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        dailyMetricsService.refresh(principal.getUserId(),
                new TradeFilter(null, null, TradeStatus.CLOSED, from, to));
        return ApiResponse.ok(dailyMetricsService.list(principal.getUserId(), from, to));
    }
}
