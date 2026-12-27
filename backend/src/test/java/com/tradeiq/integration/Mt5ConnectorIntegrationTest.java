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

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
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
class Mt5ConnectorIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void registersBoundTokenDeduplicatesDealsNormalizesPartialCloseAndRevokes() throws Exception {
        TestAccount testAccount = createUserAndAccount();
        String userToken = testAccount.userToken();
        long accountId = testAccount.accountId();
        MvcResult registration = mockMvc.perform(post("/api/v1/connector/register")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("accountId", accountId))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.accountId").value(accountId))
                .andExpect(jsonPath("$.data.accountLogin").value("123456"))
                .andExpect(jsonPath("$.data.server").value("Demo"))
                .andReturn();

        JsonNode registered = objectMapper.readTree(registration.getResponse().getContentAsString()).path("data");
        String connectorToken = registered.path("token").asText();
        long connectionId = registered.path("connectionId").asLong();

        mockMvc.perform(get("/api/v1/connector/sync-config"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/connector/sync-config")
                        .header("X-Connector-Token", connectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overlapSeconds").value(120))
                .andExpect(jsonPath("$.data.accountId").value(accountId))
                .andExpect(jsonPath("$.data.accountLogin").value("123456"))
                .andExpect(jsonPath("$.data.server").value("Demo"));
        mockMvc.perform(post("/api/v1/connector/account-snapshot")
                        .header("X-Connector-Token", connectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "accountLogin", "wrong-login",
                                "server", "Demo",
                                "balance", 1000,
                                "equity", 1000,
                                "currency", "USD"
                        ))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/connector/account-snapshot")
                        .header("X-Connector-Token", connectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "accountLogin", "123456",
                                "server", "demo",
                                "balance", 1000,
                                "equity", 1010,
                                "currency", "USD"
                        ))))
                .andExpect(status().isOk());

        Map<String, Object> opening = deal(1001, "IN", "BUY", "2026-01-01T10:00:00Z", "1.0", "100.0", "0", "-0.5", "0");
        Map<String, Object> partialClose = deal(1002, "OUT", "SELL", "2026-01-01T11:00:00Z", "0.4", "110.0", "40", "-0.4", "0.1");
        Map<String, Object> firstBatch = Map.of(
                "windowEnd", "2026-01-01T11:00:00Z",
                "deals", List.of(opening, partialClose)
        );
        mockMvc.perform(post("/api/v1/connector/deals/batch")
                        .header("X-Connector-Token", connectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(firstBatch)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accepted").value(2))
                .andExpect(jsonPath("$.data.duplicates").value(0));

        mockMvc.perform(post("/api/v1/connector/deals/batch")
                        .header("X-Connector-Token", connectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(firstBatch)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accepted").value(0))
                .andExpect(jsonPath("$.data.duplicates").value(2));

        Map<String, Object> finalClose = deal(1003, "OUT", "SELL", "2026-01-01T12:00:00Z", "0.6", "120.0", "60", "-0.6", "-0.2");
        mockMvc.perform(post("/api/v1/connector/deals/batch")
                        .header("X-Connector-Token", connectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "windowEnd", "2026-01-01T12:00:00Z",
                                "deals", List.of(finalClose)
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accepted").value(1));

        MvcResult tradesResult = mockMvc.perform(get("/api/v1/trades")
                        .header("Authorization", "Bearer " + userToken)
                        .param("accountId", Long.toString(accountId)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode trades = objectMapper.readTree(tradesResult.getResponse().getContentAsString())
                .path("data").path("content");
        assertThat(trades).hasSize(2);
        assertThat(new BigDecimal(trades.get(0).path("volume").asText())).isEqualByComparingTo("0.6");
        assertThat(new BigDecimal(trades.get(0).path("entryPrice").asText())).isEqualByComparingTo("100.0");
        assertThat(new BigDecimal(trades.get(0).path("commission").asText())).isEqualByComparingTo("0.9");
        assertThat(new BigDecimal(trades.get(1).path("volume").asText())).isEqualByComparingTo("0.4");
        assertThat(new BigDecimal(trades.get(1).path("commission").asText())).isEqualByComparingTo("0.6");

        Map<String, Object> position = Map.ofEntries(
                Map.entry("ticket", 2001),
                Map.entry("positionId", 2001),
                Map.entry("symbol", "EURUSD"),
                Map.entry("side", "BUY"),
                Map.entry("volume", 0.2),
                Map.entry("priceOpen", 1.1),
                Map.entry("priceCurrent", 1.2),
                Map.entry("profit", 20),
                Map.entry("swap", 0),
                Map.entry("openedAt", "2026-01-01T10:00:00Z"),
                Map.entry("updatedAt", "2026-01-01T12:00:00Z")
        );
        mockMvc.perform(put("/api/v1/connector/positions/snapshot")
                        .header("X-Connector-Token", connectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("positions", List.of(position)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(1));
        mockMvc.perform(put("/api/v1/connector/positions/snapshot")
                        .header("X-Connector-Token", connectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"positions": []}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(0));

        mockMvc.perform(delete("/api/v1/connector/connections/{id}", connectionId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/connector/sync-config")
                        .header("X-Connector-Token", connectorToken))
                .andExpect(status().isUnauthorized());
    }

    private TestAccount createUserAndAccount() throws Exception {
        MvcResult registration = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "MT5 Trader",
                                "email", "mt5-connector-" + UUID.randomUUID() + "@tradeiq.test",
                                "password", "StrongPassword123"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String userToken = objectMapper.readTree(registration.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();

        MvcResult account = mockMvc.perform(post("/api/v1/accounts")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "platform": "MT5",
                                  "broker": "Test Broker",
                                  "accountLogin": "123456",
                                  "server": "Demo",
                                  "currency": "USD",
                                  "initialBalance": 1000
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long accountId = objectMapper.readTree(account.getResponse().getContentAsString())
                .path("data").path("id").asLong();
        return new TestAccount(userToken, accountId);
    }

    private static Map<String, Object> deal(
            long ticket,
            String entry,
            String side,
            String time,
            String volume,
            String price,
            String profit,
            String commission,
            String swap
    ) {
        return Map.ofEntries(
                Map.entry("ticket", ticket),
                Map.entry("orderTicket", ticket + 100),
                Map.entry("positionId", 5001),
                Map.entry("symbol", "EURUSD"),
                Map.entry("side", side),
                Map.entry("entryType", entry),
                Map.entry("volume", new BigDecimal(volume)),
                Map.entry("price", new BigDecimal(price)),
                Map.entry("dealTime", Instant.parse(time).toString()),
                Map.entry("profit", new BigDecimal(profit)),
                Map.entry("commission", new BigDecimal(commission)),
                Map.entry("swap", new BigDecimal(swap))
        );
    }

    private record TestAccount(String userToken, long accountId) {
    }
}
