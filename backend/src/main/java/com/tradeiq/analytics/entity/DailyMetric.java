package com.tradeiq.analytics.entity;

import com.tradeiq.account.entity.TradingAccount;
import com.tradeiq.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "daily_metrics")
@EntityListeners(AuditingEntityListener.class)
public class DailyMetric {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id")
    private TradingAccount account;

    @Column(name = "metric_date", nullable = false)
    private LocalDate metricDate;

    @Column(name = "trade_count", nullable = false)
    private int tradeCount;
    @Column(name = "winning_trades", nullable = false)
    private int winningTrades;
    @Column(name = "losing_trades", nullable = false)
    private int losingTrades;
    @Column(name = "breakeven_trades", nullable = false)
    private int breakevenTrades;
    @Column(name = "net_profit", nullable = false, precision = 19, scale = 4)
    private BigDecimal netProfit = BigDecimal.ZERO;
    @Column(name = "gross_profit", nullable = false, precision = 19, scale = 4)
    private BigDecimal grossProfit = BigDecimal.ZERO;
    @Column(name = "gross_loss", nullable = false, precision = 19, scale = 4)
    private BigDecimal grossLoss = BigDecimal.ZERO;
    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal equity = BigDecimal.ZERO;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
