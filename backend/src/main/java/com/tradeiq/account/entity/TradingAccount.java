package com.tradeiq.account.entity;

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
@Table(name = "trading_accounts")
@EntityListeners(AuditingEntityListener.class)
public class TradingAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private AccountPlatform platform;

    @Column(nullable = false, length = 120)
    private String broker;

    @Column(name = "account_login", nullable = false, length = 64)
    private String accountLogin;

    @Column(nullable = false, length = 120)
    private String server;

    @Column(nullable = false, length = 16)
    private String currency = "USD";

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal balance = BigDecimal.ZERO;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal equity = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private AccountStatus status = AccountStatus.ACTIVE;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public TradingAccount(
            User user,
            AccountPlatform platform,
            String broker,
            String accountLogin,
            String server,
            String currency,
            BigDecimal initialBalance
    ) {
        this.user = user;
        this.platform = platform;
        this.broker = broker;
        this.accountLogin = accountLogin;
        this.server = server;
        this.currency = currency;
        BigDecimal starting = initialBalance != null ? initialBalance : BigDecimal.ZERO;
        this.balance = starting;
        this.equity = starting;
        this.status = AccountStatus.ACTIVE;
    }
}
