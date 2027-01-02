package com.tradeiq.trade.entity;

import com.tradeiq.account.entity.TradingAccount;
import com.tradeiq.analytics.entity.Strategy;
import com.tradeiq.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "trades")
@EntityListeners(AuditingEntityListener.class)
public class Trade {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private TradingAccount account;

    @Column(nullable = false, length = 32)
    private String symbol;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TradeSide side;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TradeStatus status = TradeStatus.CLOSED;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TradeSource source = TradeSource.MANUAL;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal volume;

    @Column(name = "entry_price", nullable = false, precision = 19, scale = 6)
    private BigDecimal entryPrice;

    @Column(name = "exit_price", precision = 19, scale = 6)
    private BigDecimal exitPrice;

    @Column(name = "entry_time", nullable = false)
    private Instant entryTime;

    @Column(name = "exit_time")
    private Instant exitTime;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal profit = BigDecimal.ZERO;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal commission = BigDecimal.ZERO;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal swap = BigDecimal.ZERO;

    @Column(length = 2000)
    private String notes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "strategy_id")
    private Strategy strategy;

    @Column(precision = 19, scale = 4)
    private BigDecimal mae;

    @Column(precision = 19, scale = 4)
    private BigDecimal mfe;

    @Column(name = "r_multiple", precision = 19, scale = 6)
    private BigDecimal rMultiple;

    @Column(name = "external_id", length = 160)
    private String externalId;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Trade(
            User user,
            TradingAccount account,
            String symbol,
            TradeSide side,
            TradeStatus status,
            TradeSource source,
            BigDecimal volume,
            BigDecimal entryPrice,
            BigDecimal exitPrice,
            Instant entryTime,
            Instant exitTime,
            BigDecimal profit,
            BigDecimal commission,
            BigDecimal swap,
            String notes
    ) {
        this.user = user;
        this.account = account;
        this.symbol = symbol;
        this.side = side;
        this.status = status;
        this.source = source;
        this.volume = volume;
        this.entryPrice = entryPrice;
        this.exitPrice = exitPrice;
        this.entryTime = entryTime;
        this.exitTime = exitTime;
        this.profit = profit;
        this.commission = commission;
        this.swap = swap;
        this.notes = notes;
    }

    public void updateFromSync(
            TradeSide side,
            BigDecimal volume,
            BigDecimal entryPrice,
            BigDecimal exitPrice,
            Instant entryTime,
            Instant exitTime,
            BigDecimal profit,
            BigDecimal commission,
            BigDecimal swap,
            String notes
    ) {
        this.side = side;
        this.status = TradeStatus.CLOSED;
        this.source = TradeSource.MT5;
        this.volume = volume;
        this.entryPrice = entryPrice;
        this.exitPrice = exitPrice;
        this.entryTime = entryTime;
        this.exitTime = exitTime;
        this.profit = profit;
        this.commission = commission;
        this.swap = swap;
        this.notes = notes;
    }

    /**
     * Realized net P&L = gross profit - commission fee + swap.
     */
    public BigDecimal calculateNetProfit() {
        BigDecimal gross = profit != null ? profit : BigDecimal.ZERO;
        BigDecimal fee = commission != null ? commission : BigDecimal.ZERO;
        BigDecimal swapAmt = swap != null ? swap : BigDecimal.ZERO;
        return gross.subtract(fee).add(swapAmt);
    }
}
