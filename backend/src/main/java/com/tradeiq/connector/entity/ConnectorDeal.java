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
@Table(name = "deals", uniqueConstraints = @UniqueConstraint(
        name = "uq_deals_connection_ticket",
        columnNames = {"connection_id", "ticket"}
))
public class ConnectorDeal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "connection_id", nullable = false)
    private AccountConnection connection;

    @Column(nullable = false)
    private Long ticket;

    @Column(name = "order_ticket", nullable = false)
    private Long orderTicket;

    @Column(name = "position_id", nullable = false)
    private Long positionId;

    @Column(nullable = false, length = 32)
    private String symbol;

    @Column(nullable = false, length = 8)
    private String side;

    @Column(name = "entry_type", nullable = false, length = 12)
    private String entryType;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal volume;

    @Column(nullable = false, precision = 19, scale = 6)
    private BigDecimal price;

    @Column(name = "deal_time", nullable = false)
    private Instant dealTime;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal profit;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal commission;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal swap;

    @Column(length = 512)
    private String comment;

    public ConnectorDeal(
            AccountConnection connection, Long ticket, Long orderTicket, Long positionId,
            String symbol, String side, String entryType, BigDecimal volume, BigDecimal price,
            Instant dealTime, BigDecimal profit, BigDecimal commission, BigDecimal swap, String comment
    ) {
        this.connection = connection;
        this.ticket = ticket;
        this.orderTicket = orderTicket;
        this.positionId = positionId;
        this.symbol = symbol;
        this.side = side;
        this.entryType = entryType;
        this.volume = volume;
        this.price = price;
        this.dealTime = dealTime;
        this.profit = profit;
        this.commission = commission;
        this.swap = swap;
        this.comment = comment;
    }
}
