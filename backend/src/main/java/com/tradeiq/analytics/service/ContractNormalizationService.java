package com.tradeiq.analytics.service;

import com.tradeiq.analytics.entity.ContractSpec;
import com.tradeiq.analytics.repository.ContractSpecRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ContractNormalizationService {
    private final ContractSpecRepository contractSpecRepository;

    public BigDecimal normalizeProfit(String symbol, BigDecimal profit,
                                      String accountCurrency) {
        if (profit == null) return BigDecimal.ZERO;
        String normalizedSymbol = symbol == null ? "" : symbol.trim().toUpperCase(Locale.ROOT);
        String normalizedAccount = accountCurrency == null ? "" :
                accountCurrency.trim().toUpperCase(Locale.ROOT);
        ContractSpec spec = contractSpecRepository.findBySymbolIgnoreCase(normalizedSymbol).orElse(null);
        if (spec == null) return profit.setScale(4, RoundingMode.HALF_UP);

        BigDecimal normalized = profit.multiply(spec.getContractSize())
                .divide(spec.getTickSize(), 10, RoundingMode.HALF_UP)
                .multiply(spec.getTickValue());
        String profitCurrency = spec.getProfitCurrency() == null ? normalizedAccount :
                spec.getProfitCurrency().trim().toUpperCase(Locale.ROOT);
        if (profitCurrency.equals(normalizedAccount) || normalizedAccount.isEmpty()) {
            return normalized.setScale(4, RoundingMode.HALF_UP);
        }
        return normalized.setScale(4, RoundingMode.HALF_UP);
    }

    public String normalizeCurrency(String currency) {
        return currency == null ? "USD" : currency.trim().toUpperCase(Locale.ROOT);
    }
}
