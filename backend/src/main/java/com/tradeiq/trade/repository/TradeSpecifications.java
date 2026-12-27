package com.tradeiq.trade.repository;

import com.tradeiq.trade.dto.TradeFilter;
import com.tradeiq.trade.entity.Trade;
import com.tradeiq.trade.entity.TradeStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class TradeSpecifications {

    private TradeSpecifications() {
    }

    public static Specification<Trade> withFilter(Long userId, TradeFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("user").get("id"), userId));

            if (filter != null) {
                if (filter.accountId() != null) {
                    predicates.add(cb.equal(root.get("account").get("id"), filter.accountId()));
                }
                if (filter.symbol() != null && !filter.symbol().isBlank()) {
                    String pattern = "%" + filter.symbol().trim().toUpperCase(Locale.ROOT) + "%";
                    predicates.add(cb.like(cb.upper(root.get("symbol")), pattern));
                }
                if (filter.status() != null) {
                    predicates.add(cb.equal(root.get("status"), filter.status()));
                }
                if (filter.from() != null) {
                    Instant fromInstant = filter.from().atStartOfDay(ZoneOffset.UTC).toInstant();
                    predicates.add(cb.greaterThanOrEqualTo(root.get("entryTime"), fromInstant));
                }
                if (filter.to() != null) {
                    Instant toExclusive = filter.to().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
                    predicates.add(cb.lessThan(root.get("entryTime"), toExclusive));
                }
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    public static Specification<Trade> closedForAnalytics(Long userId, TradeFilter filter) {
        TradeFilter closedFilter = filter == null
                ? new TradeFilter(null, null, TradeStatus.CLOSED, null, null)
                : new TradeFilter(filter.accountId(), filter.symbol(), TradeStatus.CLOSED, filter.from(), filter.to());

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("user").get("id"), userId));
            predicates.add(cb.equal(root.get("status"), TradeStatus.CLOSED));

            if (closedFilter.accountId() != null) {
                predicates.add(cb.equal(root.get("account").get("id"), closedFilter.accountId()));
            }
            if (closedFilter.symbol() != null && !closedFilter.symbol().isBlank()) {
                String pattern = "%" + closedFilter.symbol().trim().toUpperCase(Locale.ROOT) + "%";
                predicates.add(cb.like(cb.upper(root.get("symbol")), pattern));
            }
            if (closedFilter.from() != null) {
                Instant fromInstant = closedFilter.from().atStartOfDay(ZoneOffset.UTC).toInstant();
                predicates.add(cb.greaterThanOrEqualTo(root.get("exitTime"), fromInstant));
            }
            if (closedFilter.to() != null) {
                Instant toExclusive = closedFilter.to().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
                predicates.add(cb.lessThan(root.get("exitTime"), toExclusive));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
