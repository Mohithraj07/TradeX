package com.tradex.account.controller;

import com.tradex.account.dto.AccountDto;
import com.tradex.account.dto.AccountResetRequest;
import com.tradex.account.entity.AccountReset;
import com.tradex.account.service.AccountService;
import com.tradex.auth.security.SecurityUtils;
import com.tradex.common.response.ApiResponse;
import com.tradex.ledger.entity.LedgerEntry;
import com.tradex.ledger.service.LedgerService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/account")
public class AccountController {

    private final AccountService accountService;
    private final LedgerService ledgerService;

    public AccountController(AccountService accountService, LedgerService ledgerService) {
        this.accountService = accountService;
        this.ledgerService = ledgerService;
    }

    @GetMapping
    public ApiResponse<AccountDto> getAccount() {
        return ApiResponse.ok(accountService.getAccount(SecurityUtils.currentUserId()));
    }

    @GetMapping("/balance")
    public ApiResponse<Map<String, Object>> getBalance() {
        AccountDto a = accountService.getAccount(SecurityUtils.currentUserId());
        return ApiResponse.ok(Map.of(
                "availableBalance", a.availableBalance(),
                "reservedBalance", a.reservedBalance(),
                "initialCapital", a.initialCapital(),
                "realizedPnl", a.realizedPnl(),
                "baseCurrency", a.baseCurrency()
        ));
    }

    @PostMapping("/reset")
    public ApiResponse<AccountDto> resetAccount(@Valid @RequestBody AccountResetRequest req) {
        return ApiResponse.ok("Paper trading account reset successfully",
                accountService.resetAccount(SecurityUtils.currentUserId(), req));
    }

    @GetMapping("/resets")
    public ApiResponse<List<AccountReset>> getResetHistory() {
        return ApiResponse.ok(accountService.getResetHistory(SecurityUtils.currentUserId()));
    }

    @GetMapping("/ledger")
    public ApiResponse<Page<LedgerEntry>> getLedger(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(200, Math.max(1, size));
        var userId = SecurityUtils.currentUserId();
        var account = accountService.getAccountEntity(userId);
        return ApiResponse.ok(ledgerService.getAccountLedger(userId, account.getId(), PageRequest.of(safePage, safeSize)));
    }
}
