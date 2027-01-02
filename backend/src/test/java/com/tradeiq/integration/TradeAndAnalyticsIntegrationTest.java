package com.tradeiq.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TradeAndAnalyticsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void managesTradesFiltersResultsEnforcesOwnershipAndCalculatesAnalytics() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String ownerToken = register("owner-" + suffix);
        long accountId = createAccount(ownerToken, suffix);

        long firstTradeId = createTrade(ownerToken, accountId, """
                {
                  "symbol": "EURUSD", "side": "BUY", "volume": 0.1,
                  "entryPrice": 1.08, "exitPrice": 1.09,
                  "entryTime": "2026-07-05T10:00:00Z", "exitTime": "2026-07-05T11:00:00Z",
                  "profit": 100, "commission": 5, "swap": 0
                }
                """);
        long secondTradeId = createTrade(ownerToken, accountId, """
                {
                  "symbol": "XAUUSD", "side": "SELL", "volume": 0.2,
                  "entryPrice": 3400, "exitPrice": 3410,
                  "entryTime": "2026-07-06T10:00:00Z", "exitTime": "2026-07-06T11:00:00Z",
                  "profit": -50, "commission": 5, "swap": -2
                }
                """);
        createTrade(ownerToken, accountId, """
                {
                  "symbol": "EURUSD", "side": "BUY", "volume": 0.1,
                  "entryPrice": 1.08, "exitPrice": 1.08,
                  "entryTime": "2026-07-07T10:00:00Z", "exitTime": "2026-07-07T11:00:00Z",
                  "profit": 5, "commission": 5, "swap": 0
                }
                """);
        for (int i = 0; i < 7; i++) {
            int day = 8 + i;
            int profit = i % 2 == 0 ? 10 : -10;
            createTradeWithRequest(ownerToken, tradeRequest(
                    accountId,
                    "USDJPY",
                    "2026-07-%02dT10:00:00Z".formatted(day),
                    "2026-07-%02dT11:00:00Z".formatted(day),
                    profit,
                    0,
                    0
            ));
        }

        mockMvc.perform(get("/api/v1/trades")
                        .header("Authorization", "Bearer " + ownerToken)
                        .param("symbol", "eur")
                        .param("from", "2026-07-05")
                        .param("to", "2026-07-05"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(firstTradeId));

        mockMvc.perform(post("/api/v1/trades")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "accountId": %d, "symbol": "EURUSD", "side": "BUY", "volume": 0,
                                  "entryPrice": 1.08, "entryTime": "2026-07-08T10:00:00Z"
                                }
                                """.formatted(accountId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/trades")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tradeRequest(accountId, "EURUSD", "2026-07-08T11:00:00Z", "2026-07-08T10:00:00Z", 5, 0, 0)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/analytics/overview")
                        .header("Authorization", "Bearer " + ownerToken)
                        .param("from", "2026-07-05")
                        .param("to", "2026-07-14"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalTrades").value(10))
                .andExpect(jsonPath("$.data.winningTrades").value(5))
                .andExpect(jsonPath("$.data.losingTrades").value(4))
                .andExpect(jsonPath("$.data.breakevenTrades").value(1))
                .andExpect(jsonPath("$.data.winRate").value(55.56))
                .andExpect(jsonPath("$.data.netProfit").value(48))
                .andExpect(jsonPath("$.data.grossProfit").value(135))
                .andExpect(jsonPath("$.data.grossLoss").value(87))
                .andExpect(jsonPath("$.data.profitFactor").value(1.5517));

        mockMvc.perform(get("/api/v1/analytics/equity-curve")
                        .header("Authorization", "Bearer " + ownerToken)
                        .param("from", "2026-07-05")
                        .param("to", "2026-07-14"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(11))
                .andExpect(jsonPath("$.data[10].equity").value(48));

        mockMvc.perform(get("/api/v1/analytics/daily-pnl")
                        .header("Authorization", "Bearer " + ownerToken)
                        .param("from", "2026-07-05")
                        .param("to", "2026-07-14"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(10))
                .andExpect(jsonPath("$.data[0].pnl").value(95))
                .andExpect(jsonPath("$.data[1].pnl").value(-57))
                .andExpect(jsonPath("$.data[9].tradeCount").value(1));

        mockMvc.perform(get("/api/v1/analytics/advanced")
                        .header("Authorization", "Bearer " + ownerToken)
                        .param("from", "2026-07-05")
                        .param("to", "2026-07-14"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.expectancy").exists())
                .andExpect(jsonPath("$.data.maxDrawdown").exists());

        mockMvc.perform(get("/api/v1/analytics/sessions")
                        .header("Authorization", "Bearer " + ownerToken)
                        .param("from", "2026-07-05")
                        .param("to", "2026-07-14"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/analytics/symbols")
                        .header("Authorization", "Bearer " + ownerToken)
                        .param("from", "2026-07-05")
                        .param("to", "2026-07-14"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/analytics/strategies")
                        .header("Authorization", "Bearer " + ownerToken)
                        .param("from", "2026-07-05")
                        .param("to", "2026-07-14"))
                .andExpect(status().isOk());

        String otherToken = register("other-" + suffix);
        mockMvc.perform(get("/api/v1/trades")
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(0));
        mockMvc.perform(get("/api/v1/trades/{id}", firstTradeId)
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/trades")
                        .header("Authorization", "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tradeRequest(accountId, "EURUSD", "2026-07-08T10:00:00Z", "2026-07-08T11:00:00Z", 5, 0, 0)))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/trades/{id}", firstTradeId)
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tradeRequest(accountId, "EURUSD", "2026-07-05T10:00:00Z", "2026-07-05T11:00:00Z", 80, 5, 0)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.profit").value(80));

        mockMvc.perform(delete("/api/v1/trades/{id}", secondTradeId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/trades/{id}", secondTradeId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isNotFound());
    }

    private String register(String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "email": "%s@tradeiq.test",
                                  "password": "StrongPassword123"
                                }
                                """.formatted(name, name)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
    }

    private long createAccount(String token, String suffix) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/accounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "platform": "MANUAL",
                                  "broker": "Manual",
                                  "accountLogin": "%s",
                                  "server": "Local",
                                  "currency": "USD",
                                  "initialBalance": 1000
                                }
                                """.formatted(suffix)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("id").asLong();
    }

    private long createTrade(String token, long accountId, String tradeJson) throws Exception {
        return createTradeWithRequest(token, "{\"accountId\":" + accountId + "," + tradeJson.substring(1));
    }

    private long createTradeWithRequest(String token, String requestJson) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/trades")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        return response.path("data").path("id").asLong();
    }

    private String tradeRequest(
            long accountId,
            String symbol,
            String entryTime,
            String exitTime,
            int profit,
            int commission,
            int swap
    ) {
        return """
                {
                  "accountId": %d, "symbol": "%s", "side": "BUY", "volume": 0.1,
                  "entryPrice": 1.08, "exitPrice": 1.09,
                  "entryTime": "%s", "exitTime": "%s",
                  "profit": %d, "commission": %d, "swap": %d
                }
                """.formatted(accountId, symbol, entryTime, exitTime, profit, commission, swap);
    }
}
