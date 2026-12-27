package com.tradeiq.account.service;

import com.tradeiq.account.dto.AccountRequest;
import com.tradeiq.account.dto.AccountResponse;
import com.tradeiq.account.entity.AccountStatus;
import com.tradeiq.account.entity.TradingAccount;
import com.tradeiq.account.repository.TradingAccountRepository;
import com.tradeiq.common.exception.ConflictException;
import com.tradeiq.common.exception.ResourceNotFoundException;
import com.tradeiq.user.entity.User;
import com.tradeiq.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AccountService {

    private final TradingAccountRepository accountRepository;
    private final UserService userService;

    @Transactional
    public AccountResponse createAccount(Long userId, AccountRequest request) {
        User user = userService.getActiveUserById(userId);
        String broker = request.broker().trim();
        String accountLogin = request.accountLogin().trim();
        String server = request.server().trim();
        String currency = request.currency().trim().toUpperCase(Locale.ROOT);
        BigDecimal startingBalance = request.initialBalance() != null ? request.initialBalance() : BigDecimal.ZERO;

        TradingAccount existing = accountRepository
                .findByUserIdAndPlatformAndAccountLoginAndServer(
                        userId,
                        request.platform(),
                        accountLogin,
                        server
                )
                .orElse(null);

        if (existing != null) {
            if (existing.getStatus() == AccountStatus.ACTIVE) {
                throw new ConflictException("This trading account is already connected");
            }
            existing.setBroker(broker);
            existing.setCurrency(currency);
            existing.setBalance(startingBalance);
            existing.setEquity(startingBalance);
            existing.setStatus(AccountStatus.ACTIVE);
            return AccountResponse.from(accountRepository.save(existing));
        }

        TradingAccount account = new TradingAccount(
                user,
                request.platform(),
                broker,
                accountLogin,
                server,
                currency,
                startingBalance
        );
        return AccountResponse.from(accountRepository.save(account));
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> listAccounts(Long userId) {
        return accountRepository
                .findAllByUserIdAndStatusOrderByCreatedAtDesc(userId, AccountStatus.ACTIVE)
                .stream()
                .map(AccountResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(Long userId, Long accountId) {
        TradingAccount account = findOwnedActiveAccount(userId, accountId);
        return AccountResponse.from(account);
    }

    @Transactional
    public void disconnectAccount(Long userId, Long accountId) {
        TradingAccount account = findOwnedActiveAccount(userId, accountId);
        account.setStatus(AccountStatus.DISCONNECTED);
        accountRepository.save(account);
    }

    @Transactional(readOnly = true)
    public TradingAccount getOwnedActiveAccount(Long userId, Long accountId) {
        return findOwnedActiveAccount(userId, accountId);
    }

    private TradingAccount findOwnedActiveAccount(Long userId, Long accountId) {
        return accountRepository.findByIdAndUserIdAndStatus(accountId, userId, AccountStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Trading account not found"));
    }
}
