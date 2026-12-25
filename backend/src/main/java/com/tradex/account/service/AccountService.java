package com.tradex.account.service;

import com.tradex.account.dto.AccountDto;
import com.tradex.account.dto.AccountResetRequest;
import com.tradex.account.entity.AccountReset;
import com.tradex.account.entity.TradingAccount;
import com.tradex.account.repository.AccountResetRepository;
import com.tradex.account.repository.TradingAccountRepository;
import com.tradex.common.enums.OrderStatus;
import com.tradex.common.exception.TradeXException;
import com.tradex.ledger.service.LedgerService;
import com.tradex.order.entity.Order;
import com.tradex.order.repository.OrderRepository;
import com.tradex.portfolio.entity.Holding;
import com.tradex.portfolio.repository.HoldingRepository;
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
    private final OrderRepository orderRepository;
    private final HoldingRepository holdingRepository;
    private final LedgerService ledgerService;
    private final BigDecimal defaultInitialCapital;
    private final String defaultBaseCurrency;

    public AccountService(
            TradingAccountRepository accountRepository,
            AccountResetRepository resetRepository,
            OrderRepository orderRepository,
            HoldingRepository holdingRepository,
            LedgerService ledgerService,
            @Value("${tradex.trading.default-initial-capital:5000000.00}") BigDecimal defaultInitialCapital,
            @Value("${tradex.trading.default-base-currency:INR}") String defaultBaseCurrency) {
        this.accountRepository = accountRepository;
        this.resetRepository = resetRepository;
        this.orderRepository = orderRepository;
        this.holdingRepository = holdingRepository;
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

        // Cancel all pending orders so reservations cannot leak after reset
        List<Order> userOrders = orderRepository.findByUserIdOrderByCreatedAtDesc(userId);
        for (Order o : userOrders) {
            if (o.getStatus() == OrderStatus.OPEN || o.getStatus() == OrderStatus.TRIGGER_PENDING || o.getStatus() == OrderStatus.PARTIALLY_FILLED) {
                o.setStatus(OrderStatus.CANCELLED);
                o.setReservedAmountInr(BigDecimal.ZERO);
                orderRepository.save(o);
            }
        }

        // Write off active holdings cleanly into the immutable ledger so reset cannot create free securities + cash
        List<Holding> holdings = holdingRepository.findByUserIdAndAccountIdOrderBySymbolAsc(userId, account.getId());
        for (Holding h : holdings) {
            if (h.getQuantity().compareTo(BigDecimal.ZERO) > 0 || h.getInvestedAmountInr().compareTo(BigDecimal.ZERO) > 0) {
                if (h.getInvestedAmountInr().compareTo(BigDecimal.ZERO) > 0) {
                    ledgerService.recordDoubleEntry(
                            account.getId(), userId, "ACCOUNT_RESET_HOLDING", audit.getId(),
                            "VIRTUAL_CAPITAL_EQUITY", "HOLDINGS_ASSET", h.getInvestedAmountInr(), account.getBaseCurrency(),
                            "Paper account reset cleared holding " + h.getSymbol() + " (" + h.getQuantity().stripTrailingZeros().toPlainString() + ")"
                    );
                }
                h.setQuantity(BigDecimal.ZERO);
                h.setReservedQuantity(BigDecimal.ZERO);
                h.setAvgBuyPrice(BigDecimal.ZERO);
                h.setInvestedAmount(BigDecimal.ZERO);
                h.setInvestedAmountInr(BigDecimal.ZERO);
                holdingRepository.save(h);
            }
        }

        // Preserve audit ledger — append adjustment entry rather than deleting records
        BigDecimal totalCashBefore = previousAvailable.add(account.getReservedBalance());
        BigDecimal delta = newCapital.subtract(totalCashBefore);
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
