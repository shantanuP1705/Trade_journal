package com.tradeiq.account.dto;

import com.tradeiq.account.entity.AccountPlatform;
import com.tradeiq.account.entity.AccountStatus;
import com.tradeiq.account.entity.TradingAccount;

import java.math.BigDecimal;
import java.time.Instant;

public record AccountResponse(
        Long id,
        AccountPlatform platform,
        String broker,
        String accountLogin,
        String server,
        String currency,
        BigDecimal balance,
        BigDecimal equity,
        AccountStatus status,
        Instant createdAt,
        Instant updatedAt
) {
    public static AccountResponse from(TradingAccount account) {
        return new AccountResponse(
                account.getId(),
                account.getPlatform(),
                account.getBroker(),
                account.getAccountLogin(),
                account.getServer(),
                account.getCurrency(),
                account.getBalance(),
                account.getEquity(),
                account.getStatus(),
                account.getCreatedAt(),
                account.getUpdatedAt()
        );
    }
}
