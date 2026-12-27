package com.tradeiq.account.controller;

import com.tradeiq.account.dto.AccountRequest;
import com.tradeiq.account.dto.AccountResponse;
import com.tradeiq.account.service.AccountService;
import com.tradeiq.common.response.ApiResponse;
import com.tradeiq.common.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    @PostMapping
    public ResponseEntity<ApiResponse<AccountResponse>> createAccount(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AccountRequest request
    ) {
        AccountResponse created = accountService.createAccount(principal.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(created));
    }

    @GetMapping
    public ApiResponse<List<AccountResponse>> listAccounts(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(accountService.listAccounts(principal.getUserId()));
    }

    @GetMapping("/{id}")
    public ApiResponse<AccountResponse> getAccount(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        return ApiResponse.ok(accountService.getAccount(principal.getUserId(), id));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> disconnectAccount(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        accountService.disconnectAccount(principal.getUserId(), id);
        return ApiResponse.ok();
    }
}
