package com.tradeiq.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthAndAccountIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullAuthAndAccountIsolationFlow() throws Exception {
        // 1. Register user A
        String registerA = """
                {
                  "name": "Trader One",
                  "email": "trader1@tradeiq.test",
                  "password": "StrongPassword123"
                }
                """;
        MvcResult regResultA = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerA))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.user.email").value("trader1@tradeiq.test"))
                .andExpect(cookie().exists("tradeiq_refresh_token"))
                .andExpect(cookie().httpOnly("tradeiq_refresh_token", true))
                .andReturn();

        Cookie refreshCookieA = regResultA.getResponse().getCookie("tradeiq_refresh_token");
        assertThat(refreshCookieA).isNotNull();

        // 2. Reject invalid password login
        String badLogin = """
                {
                  "email": "trader1@tradeiq.test",
                  "password": "WrongPassword"
                }
                """;
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badLogin))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));

        // 3. Valid login
        String goodLogin = """
                {
                  "email": "trader1@tradeiq.test",
                  "password": "StrongPassword123"
                }
                """;
        MvcResult loginResultA = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(goodLogin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();

        JsonNode loginJsonA = objectMapper.readTree(loginResultA.getResponse().getContentAsString());
        String tokenA = loginJsonA.path("data").path("accessToken").asText();

        // 4. Reject unauthenticated /users/me and /accounts
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/accounts"))
                .andExpect(status().isUnauthorized());

        // 5. Fetch current user
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("trader1@tradeiq.test"));

        // 6. Create trading account for User A
        String createAccountJson = """
                {
                  "platform": "MT5",
                  "broker": "FundingPips",
                  "accountLogin": "12345678",
                  "server": "Demo-Server",
                  "currency": "USD",
                  "initialBalance": 5000.00
                }
                """;
        MvcResult accountResult = mockMvc.perform(post("/api/v1/accounts")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createAccountJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.broker").value("FundingPips"))
                .andExpect(jsonPath("$.data.currency").value("USD"))
                .andReturn();

        long accountId = objectMapper.readTree(accountResult.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 7. Register User B and verify cross-account isolation
        String registerB = """
                {
                  "name": "Trader Two",
                  "email": "trader2@tradeiq.test",
                  "password": "StrongPassword123"
                }
                """;
        MvcResult regResultB = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerB))
                .andExpect(status().isCreated())
                .andReturn();

        String tokenB = objectMapper.readTree(regResultB.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();

        mockMvc.perform(get("/api/v1/accounts/{id}", accountId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/accounts/{id}", accountId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // 8. Refresh token rotation and logout revocation
        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookieA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andReturn();

        Cookie rotatedCookie = refreshResult.getResponse().getCookie("tradeiq_refresh_token");
        assertThat(rotatedCookie).isNotNull();

        mockMvc.perform(post("/api/v1/auth/logout")
                        .cookie(rotatedCookie))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(rotatedCookie))
                .andExpect(status().isUnauthorized());

        // 9. User A disconnects own account
        mockMvc.perform(delete("/api/v1/accounts/{id}", accountId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/accounts/{id}", accountId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());
    }
}
