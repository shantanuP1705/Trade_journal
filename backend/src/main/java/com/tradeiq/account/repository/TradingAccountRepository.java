package com.tradeiq.account.repository;

import com.tradeiq.account.entity.AccountPlatform;
import com.tradeiq.account.entity.AccountStatus;
import com.tradeiq.account.entity.TradingAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TradingAccountRepository extends JpaRepository<TradingAccount, Long> {

    List<TradingAccount> findAllByUserIdAndStatusOrderByCreatedAtDesc(Long userId, AccountStatus status);

    Optional<TradingAccount> findByIdAndUserIdAndStatus(Long id, Long userId, AccountStatus status);

    Optional<TradingAccount> findByUserIdAndPlatformAndAccountLoginAndServer(
            Long userId,
            AccountPlatform platform,
            String accountLogin,
            String server
    );
}
