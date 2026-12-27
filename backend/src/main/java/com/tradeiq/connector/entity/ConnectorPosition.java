package com.tradeiq.connector.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "positions", uniqueConstraints = @UniqueConstraint(
        name = "uq_positions_connection_ticket",
        columnNames = {"connection_id", "ticket"}
))
public class ConnectorPosition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "connection_id", nullable = false)
    private AccountConnection connection;

    @Column(nullable = false)
    private Long ticket;

    @Column(name = "position_id", nullable = false)
    private Long positionId;

    @Column(nullable = false, length = 32)
    private String symbol;

    @Column(nullable = false, length = 8)
    private String side;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal volume;

    @Column(name = "price_open", nullable = false, precision = 19, scale = 6)
    private BigDecimal priceOpen;

    @Column(name = "price_current", nullable = false, precision = 19, scale = 6)
    private BigDecimal priceCurrent;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal profit;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal swap;

    @Column(name = "opened_at", nullable = false)
    private Instant openedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public ConnectorPosition(
            AccountConnection connection, Long ticket, Long positionId, String symbol, String side,
            BigDecimal volume, BigDecimal priceOpen, BigDecimal priceCurrent, BigDecimal profit,
            BigDecimal swap, Instant openedAt, Instant updatedAt
    ) {
        this.connection = connection;
        this.ticket = ticket;
        this.positionId = positionId;
        this.symbol = symbol;
        this.side = side;
        this.volume = volume;
        this.priceOpen = priceOpen;
        this.priceCurrent = priceCurrent;
        this.profit = profit;
        this.swap = swap;
        this.openedAt = openedAt;
        this.updatedAt = updatedAt;
    }
}
