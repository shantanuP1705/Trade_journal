package com.tradeiq.analytics.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "contract_specs")
public class ContractSpec {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 32)
    private String symbol;
    @Column(name = "base_currency", length = 16)
    private String baseCurrency;
    @Column(name = "quote_currency", length = 16)
    private String quoteCurrency;
    @Column(name = "account_currency", length = 16)
    private String accountCurrency;
    @Column(name = "contract_size", nullable = false, precision = 19, scale = 8)
    private BigDecimal contractSize = BigDecimal.ONE;
    @Column(name = "tick_size", nullable = false, precision = 19, scale = 10)
    private BigDecimal tickSize = BigDecimal.ONE;
    @Column(name = "tick_value", nullable = false, precision = 19, scale = 8)
    private BigDecimal tickValue = BigDecimal.ONE;
    @Column(name = "profit_currency", length = 16)
    private String profitCurrency;
}
