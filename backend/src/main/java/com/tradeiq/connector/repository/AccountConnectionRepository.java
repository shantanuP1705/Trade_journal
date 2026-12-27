package com.tradeiq.connector.repository;

import com.tradeiq.connector.entity.AccountConnection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccountConnectionRepository extends JpaRepository<AccountConnection, Long> {

    Optional<AccountConnection> findByTradingAccountId(Long tradingAccountId);

    Optional<AccountConnection> findByTokenHashAndRevokedAtIsNull(String tokenHash);

    Optional<AccountConnection> findByIdAndTradingAccountUserId(Long id, Long userId);
}
