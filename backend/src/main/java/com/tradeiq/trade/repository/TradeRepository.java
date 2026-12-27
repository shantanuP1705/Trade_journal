package com.tradeiq.trade.repository;

import com.tradeiq.trade.entity.Trade;
import com.tradeiq.trade.entity.TradeSource;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface TradeRepository extends JpaRepository<Trade, Long>, JpaSpecificationExecutor<Trade> {

    Optional<Trade> findByIdAndUserId(Long id, Long userId);

    Optional<Trade> findByAccount_IdAndSourceAndExternalId(Long accountId, TradeSource source, String externalId);
}
