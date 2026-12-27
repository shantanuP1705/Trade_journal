package com.tradeiq.account;

import com.tradeiq.account.dto.AccountRequest;
import com.tradeiq.account.dto.AccountResponse;
import com.tradeiq.account.entity.AccountPlatform;
import com.tradeiq.account.entity.AccountStatus;
import com.tradeiq.account.entity.TradingAccount;
import com.tradeiq.account.repository.TradingAccountRepository;
import com.tradeiq.account.service.AccountService;
import com.tradeiq.common.exception.ConflictException;
import com.tradeiq.common.exception.ResourceNotFoundException;
import com.tradeiq.user.entity.User;
import com.tradeiq.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private TradingAccountRepository accountRepository;

    @Mock
    private UserService userService;

    @InjectMocks
    private AccountService accountService;

    @Test
    void createAccountSavesNormalizedMetadata() {
        User user = new User("Shantanu", "user@example.com", "hashed");
        user.setId(1L);
        AccountRequest request = new AccountRequest(
                AccountPlatform.MT5,
                "FundingPips",
                "12345678",
                "Demo-Server",
                "usd",
                new BigDecimal("10000.00")
        );

        when(userService.getActiveUserById(1L)).thenReturn(user);
        when(accountRepository.findByUserIdAndPlatformAndAccountLoginAndServer(
                1L, AccountPlatform.MT5, "12345678", "Demo-Server"
        )).thenReturn(Optional.empty());
        when(accountRepository.save(any(TradingAccount.class))).thenAnswer(inv -> {
            TradingAccount acc = inv.getArgument(0);
            acc.setId(10L);
            return acc;
        });

        AccountResponse response = accountService.createAccount(1L, request);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.currency()).isEqualTo("USD");
        assertThat(response.balance()).isEqualByComparingTo("10000.00");
        assertThat(response.status()).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    void createAccountRejectsDuplicateActiveAccount() {
        User user = new User("Shantanu", "user@example.com", "hashed");
        user.setId(1L);
        TradingAccount existing = new TradingAccount(
                user, AccountPlatform.MT5, "FundingPips", "12345678", "Demo-Server", "USD", BigDecimal.ZERO
        );
        existing.setId(10L);

        when(userService.getActiveUserById(1L)).thenReturn(user);
        when(accountRepository.findByUserIdAndPlatformAndAccountLoginAndServer(
                1L, AccountPlatform.MT5, "12345678", "Demo-Server"
        )).thenReturn(Optional.of(existing));

        AccountRequest request = new AccountRequest(
                AccountPlatform.MT5, "FundingPips", "12345678", "Demo-Server", "USD", null
        );

        assertThatThrownBy(() -> accountService.createAccount(1L, request))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void getAccountRejectsCrossUserAccess() {
        when(accountRepository.findByIdAndUserIdAndStatus(10L, 2L, AccountStatus.ACTIVE))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.getAccount(2L, 10L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
