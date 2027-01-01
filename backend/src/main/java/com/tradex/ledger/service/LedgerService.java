package com.tradex.ledger.service;

import com.tradex.common.enums.LedgerDirection;
import com.tradex.ledger.entity.LedgerEntry;
import com.tradex.ledger.entity.LedgerTransaction;
import com.tradex.ledger.repository.LedgerEntryRepository;
import com.tradex.ledger.repository.LedgerTransactionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class LedgerService {

    private final LedgerEntryRepository ledgerRepository;
    private final LedgerTransactionRepository transactionRepository;

    public LedgerService(
            LedgerEntryRepository ledgerRepository,
            LedgerTransactionRepository transactionRepository) {
        this.ledgerRepository = ledgerRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public UUID recordDoubleEntry(UUID accountId,
                                  UUID userId,
                                  String referenceType,
                                  UUID referenceId,
                                  String debitAccount,
                                  String creditAccount,
                                  BigDecimal amount,
                                  String currency,
                                  String description) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Ledger entry amount must be non-negative");
        }
        BigDecimal scaled = amount.setScale(4, RoundingMode.HALF_UP);
        UUID groupId = UUID.randomUUID();

        LedgerEntry debit = new LedgerEntry();
        debit.setAccountId(accountId);
        debit.setUserId(userId);
        debit.setReferenceType(referenceType);
        debit.setReferenceId(referenceId);
        debit.setEntryGroupId(groupId);
        debit.setLedgerAccount(debitAccount);
        debit.setDirection(LedgerDirection.DEBIT);
        debit.setAmount(scaled);
        debit.setCurrency(currency);
        debit.setDescription(description);

        LedgerEntry credit = new LedgerEntry();
        credit.setAccountId(accountId);
        credit.setUserId(userId);
        credit.setReferenceType(referenceType);
        credit.setReferenceId(referenceId);
        credit.setEntryGroupId(groupId);
        credit.setLedgerAccount(creditAccount);
        credit.setDirection(LedgerDirection.CREDIT);
        credit.setAmount(scaled);
        credit.setCurrency(currency);
        credit.setDescription(description);

        ledgerRepository.saveAll(List.of(debit, credit));
        return groupId;
    }

    /**
     * Phase 2 idempotent double-entry posting backed by ledger_transactions UNIQUE(idempotency_key).
     * Duplicate calls with the same idempotencyKey return the existing entryGroupId without posting again.
     */
    @Transactional
    public UUID recordIdempotentDoubleEntry(String idempotencyKey,
                                            UUID accountId,
                                            UUID userId,
                                            String referenceType,
                                            UUID referenceId,
                                            String debitAccount,
                                            String creditAccount,
                                            BigDecimal amount,
                                            String currency,
                                            String description) {
        Optional<LedgerTransaction> existing = transactionRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return existing.get().getEntryGroupId();
        }
        BigDecimal scaled = amount.setScale(4, RoundingMode.HALF_UP);
        UUID groupId = recordDoubleEntry(accountId, userId, referenceType, referenceId,
                debitAccount, creditAccount, scaled, currency, description);

        LedgerTransaction tx = new LedgerTransaction();
        tx.setIdempotencyKey(idempotencyKey);
        tx.setEntryGroupId(groupId);
        tx.setReferenceType(referenceType);
        tx.setReferenceId(referenceId);
        tx.setAccountId(accountId);
        tx.setUserId(userId);
        tx.setTotalDebit(scaled);
        tx.setTotalCredit(scaled);
        tx.setCurrency(currency);
        tx.setBalanced(true);
        transactionRepository.save(tx);
        return groupId;
    }

    public Page<LedgerEntry> getAccountLedger(UUID userId, UUID accountId, Pageable pageable) {
        return ledgerRepository.findByUserIdAndAccountIdOrderByCreatedAtDesc(userId, accountId, pageable);
    }

    public boolean isGroupBalanced(UUID entryGroupId) {
        List<LedgerEntry> entries = ledgerRepository.findByEntryGroupId(entryGroupId);
        if (entries.isEmpty()) return false;
        BigDecimal debits = entries.stream()
                .filter(e -> e.getDirection() == LedgerDirection.DEBIT)
                .map(LedgerEntry::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal credits = entries.stream()
                .filter(e -> e.getDirection() == LedgerDirection.CREDIT)
                .map(LedgerEntry::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return debits.compareTo(credits) == 0;
    }
}
