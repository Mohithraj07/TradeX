package com.tradex.account.service;

import com.tradex.account.dto.AccountDto;
import com.tradex.account.dto.AccountResetRequest;
import com.tradex.account.entity.AccountReset;
import com.tradex.account.entity.TradingAccount;
import com.tradex.account.repository.AccountResetRepository;
import com.tradex.account.repository.TradingAccountRepository;
import com.tradex.common.exception.TradeXException;
import com.tradex.ledger.service.LedgerService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Service
public class AccountService {

    private final TradingAccountRepository accountRepository;
    private final AccountResetRepository resetRepository;
    private final LedgerService ledgerService;
    private final BigDecimal defaultInitialCapital;
    private final String defaultBaseCurrency;

    public AccountService(
            TradingAccountRepository accountRepository,
            AccountResetRepository resetRepository,
            LedgerService ledgerService,
            @Value("${tradex.trading.default-initial-capital:5000000.00}") BigDecimal defaultInitialCapital,
            @Value("${tradex.trading.default-base-currency:INR}") String defaultBaseCurrency) {
        this.accountRepository = accountRepository;
        this.resetRepository = resetRepository;
        this.ledgerService = ledgerService;
        this.defaultInitialCapital = defaultInitialCapital;
        this.defaultBaseCurrency = defaultBaseCurrency;
    }

    @Transactional
    public TradingAccount createDefaultPaperAccount(UUID userId, BigDecimal requestedCapital) {
        BigDecimal capital = (requestedCapital != null && requestedCapital.compareTo(BigDecimal.ZERO) > 0)
                ? requestedCapital.setScale(4, RoundingMode.HALF_UP)
                : defaultInitialCapital.setScale(4, RoundingMode.HALF_UP);

        TradingAccount account = new TradingAccount();
        account.setUserId(userId);
        account.setAccountNumber("TX-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        account.setAccountName("Primary Paper Account");
        account.setAccountType("PAPER");
        account.setBaseCurrency(defaultBaseCurrency);
        account.setInitialCapital(capital);
        account.setAvailableBalance(capital);
        account.setReservedBalance(BigDecimal.ZERO);
        account.setRealizedPnl(BigDecimal.ZERO);
        account.setLeverageEnabled(false);
        account.setMarginEnabled(false);
        account.setShortSellEnabled(false);
        account.setDerivativesEnabled(false);
        account.setStatus("ACTIVE");

        TradingAccount saved = accountRepository.save(account);
        ledgerService.recordDoubleEntry(
                saved.getId(),
                userId,
                "INITIAL_DEPOSIT",
                saved.getId(),
                "CASH_AVAILABLE",
                "VIRTUAL_CAPITAL_EQUITY",
                capital,
                defaultBaseCurrency,
                "Initial virtual paper trading capital allocation"
        );
        return saved;
    }

    public TradingAccount getAccountEntity(UUID userId) {
        return accountRepository.findFirstByUserIdOrderByCreatedAtAsc(userId)
                .orElseThrow(() -> new TradeXException("Trading account not found", HttpStatus.NOT_FOUND));
    }

    public AccountDto getAccount(UUID userId) {
        return toDto(getAccountEntity(userId));
    }

    @Transactional
    public AccountDto resetAccount(UUID userId, AccountResetRequest req) {
        if (!req.confirmed()) {
            throw new TradeXException("Account reset requires explicit confirmation", HttpStatus.BAD_REQUEST);
        }
        TradingAccount account = accountRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new TradeXException("Trading account not found", HttpStatus.NOT_FOUND));

        BigDecimal newCapital = req.newCapital().setScale(4, RoundingMode.HALF_UP);
        BigDecimal previousAvailable = account.getAvailableBalance();
        BigDecimal previousCapital = account.getInitialCapital();

        AccountReset audit = new AccountReset();
        audit.setAccountId(account.getId());
        audit.setUserId(userId);
        audit.setPreviousCapital(previousCapital);
        audit.setPreviousAvailable(previousAvailable);
        audit.setNewCapital(newCapital);
        audit.setReason(req.reason() == null || req.reason().isBlank() ? "User-initiated paper account reset" : req.reason());
        resetRepository.save(audit);

        // Preserve audit ledger — append adjustment entry rather than deleting records
        BigDecimal delta = newCapital.subtract(previousAvailable);
        if (delta.compareTo(BigDecimal.ZERO) > 0) {
            ledgerService.recordDoubleEntry(
                    account.getId(), userId, "ACCOUNT_RESET", audit.getId(),
                    "CASH_AVAILABLE", "VIRTUAL_CAPITAL_EQUITY", delta, account.getBaseCurrency(),
                    "Paper account reset capital top-up"
            );
        } else if (delta.compareTo(BigDecimal.ZERO) < 0) {
            ledgerService.recordDoubleEntry(
                    account.getId(), userId, "ACCOUNT_RESET", audit.getId(),
                    "VIRTUAL_CAPITAL_EQUITY", "CASH_AVAILABLE", delta.abs(), account.getBaseCurrency(),
                    "Paper account reset capital reduction"
            );
        }

        account.setInitialCapital(newCapital);
        account.setAvailableBalance(newCapital);
        account.setReservedBalance(BigDecimal.ZERO);
        account.setRealizedPnl(BigDecimal.ZERO);
        accountRepository.save(account);
        return toDto(account);
    }

    public List<AccountReset> getResetHistory(UUID userId) {
        return resetRepository.findByUserIdOrderByResetAtDesc(userId);
    }

    public AccountDto toDto(TradingAccount a) {
        return new AccountDto(
                a.getId(),
                a.getAccountNumber(),
                a.getAccountName(),
                a.getAccountType(),
                a.getBaseCurrency(),
                a.getInitialCapital(),
                a.getAvailableBalance(),
                a.getReservedBalance(),
                a.getRealizedPnl(),
                a.isLeverageEnabled(),
                a.isMarginEnabled(),
                a.isShortSellEnabled(),
                a.isDerivativesEnabled(),
                a.getStatus(),
                a.getCreatedAt(),
                a.getUpdatedAt()
        );
    }
}
