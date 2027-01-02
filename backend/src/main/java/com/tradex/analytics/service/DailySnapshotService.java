package com.tradex.analytics.service;

import com.tradex.account.entity.TradingAccount;
import com.tradex.account.repository.TradingAccountRepository;
import com.tradex.account.service.AccountService;
import com.tradex.analytics.dto.PortfolioAnalyticsDto.SnapshotGenerateResponseDto;
import com.tradex.analytics.entity.DailySnapshot;
import com.tradex.analytics.repository.DailySnapshotRepository;
import com.tradex.common.enums.LedgerDirection;
import com.tradex.currency.service.CurrencyConversionService;
import com.tradex.ledger.entity.LedgerEntry;
import com.tradex.ledger.repository.LedgerEntryRepository;
import com.tradex.market.entity.MarketQuote;
import com.tradex.market.repository.MarketQuoteRepository;
import com.tradex.portfolio.entity.Holding;
import com.tradex.portfolio.repository.HoldingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Idempotent daily portfolio snapshot service for TradeX v1.3.0 Phase 3.
 * Uses Asia/Kolkata timezone for Indian trading-day reporting and enforces
 * UNIQUE(account_id, snapshot_date) protection.
 */
@Service
public class DailySnapshotService {

    private static final Logger log = LoggerFactory.getLogger(DailySnapshotService.class);
    public static final ZoneId REPORTING_ZONE = ZoneId.of("Asia/Kolkata");
    public static final List<String> EXTERNAL_CASHFLOW_REF_TYPES = List.of("INITIAL_DEPOSIT", "ACCOUNT_RESET");

    private final DailySnapshotRepository snapshotRepository;
    private final TradingAccountRepository accountRepository;
    private final AccountService accountService;
    private final HoldingRepository holdingRepository;
    private final MarketQuoteRepository quoteRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final CurrencyConversionService fxService;
    private final boolean schedulerEnabled;

    public DailySnapshotService(
            DailySnapshotRepository snapshotRepository,
            TradingAccountRepository accountRepository,
            AccountService accountService,
            HoldingRepository holdingRepository,
            MarketQuoteRepository quoteRepository,
            LedgerEntryRepository ledgerEntryRepository,
            CurrencyConversionService fxService,
            @Value("${tradex.analytics.snapshot-scheduler-enabled:true}") boolean schedulerEnabled) {
        this.snapshotRepository = snapshotRepository;
        this.accountRepository = accountRepository;
        this.accountService = accountService;
        this.holdingRepository = holdingRepository;
        this.quoteRepository = quoteRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.fxService = fxService;
        this.schedulerEnabled = schedulerEnabled;
    }

    /**
     * Runs daily at 16:15 IST (after NSE/BSE close). Never fabricates holidays.
     */
    @Scheduled(cron = "${tradex.analytics.snapshot-cron:0 15 16 * * *}", zone = "Asia/Kolkata")
    public void scheduledCaptureAllAccounts() {
        if (!schedulerEnabled) return;
        LocalDate todayIst = LocalDate.now(REPORTING_ZONE);
        List<TradingAccount> accounts = accountRepository.findAll();
        Map<UUID, MarketQuote> quoteMap = loadQuoteMap();
        int captured = 0;
        for (TradingAccount account : accounts) {
            try {
                captureForAccount(account, todayIst, quoteMap);
                captured++;
            } catch (Exception ex) {
                log.warn("Snapshot capture failed for account {}: {}", account.getId(), ex.getMessage());
            }
        }
        log.info("Daily portfolio snapshots captured for {} accounts (date={})", captured, todayIst);
    }

    /**
     * Captures or safely updates today's (IST) snapshot for the authenticated user's own account.
     */
    @Transactional
    public SnapshotGenerateResponseDto captureSnapshotForUser(UUID userId) {
        TradingAccount account = accountService.getAccountEntity(userId);
        LocalDate todayIst = LocalDate.now(REPORTING_ZONE);
        Map<UUID, MarketQuote> quoteMap = loadQuoteMap();
        boolean[] created = new boolean[1];
        DailySnapshot saved = captureForAccountInternal(account, todayIst, quoteMap, created);
        return new SnapshotGenerateResponseDto(
                saved.getSnapshotDate(),
                REPORTING_ZONE.getId(),
                created[0],
                saved.getTotalEquity(),
                saved.getCashBalance(),
                saved.getHoldingsValue(),
                saved.getNetCashflowInr(),
                saved.getValuationSource(),
                saved.getMissingPriceCount(),
                saved.getUpdatedAt()
        );
    }

    @Transactional
    public DailySnapshot captureForAccount(TradingAccount account, LocalDate snapshotDate, Map<UUID, MarketQuote> quoteMap) {
        return captureForAccountInternal(account, snapshotDate, quoteMap, new boolean[1]);
    }

    private DailySnapshot captureForAccountInternal(
            TradingAccount account,
            LocalDate snapshotDate,
            Map<UUID, MarketQuote> quoteMap,
            boolean[] createdFlag) {

        List<Holding> holdings = holdingRepository.findByUserIdAndAccountIdOrderBySymbolAsc(account.getUserId(), account.getId());

        BigDecimal investedInr = BigDecimal.ZERO;
        BigDecimal holdingsValInr = BigDecimal.ZERO;
        BigDecimal unrealizedInr = BigDecimal.ZERO;
        int missingPrices = 0;
        boolean hasLive = false;
        boolean hasSimulated = false;

        for (Holding h : holdings) {
            if (h.getQuantity().compareTo(BigDecimal.ZERO) <= 0) continue;
            MarketQuote q = quoteMap.get(h.getInstrumentId());
            BigDecimal price;
            if (q != null && q.getLastPrice() != null) {
                price = q.getLastPrice();
                if ("LIVE".equalsIgnoreCase(q.getFreshness())) hasLive = true;
                else hasSimulated = true;
            } else {
                price = h.getAvgBuyPrice();
                missingPrices++;
            }
            BigDecimal fxRate = fxService.getRateToInr(h.getCurrency());
            BigDecimal mvInr = price.multiply(h.getQuantity()).multiply(fxRate).setScale(4, RoundingMode.HALF_UP);
            investedInr = investedInr.add(h.getInvestedAmountInr());
            holdingsValInr = holdingsValInr.add(mvInr);
            unrealizedInr = unrealizedInr.add(mvInr.subtract(h.getInvestedAmountInr()));
        }

        String valuationSource;
        if (!hasLive && !hasSimulated) {
            valuationSource = missingPrices > 0 ? "COST_BASIS_FALLBACK" : "CASH_ONLY";
        } else if (hasLive && hasSimulated) {
            valuationSource = "LIVE_MIXED";
        } else if (hasLive) {
            valuationSource = "LIVE";
        } else {
            valuationSource = "SIMULATED_ONLY";
        }

        BigDecimal cash = account.getAvailableBalance().setScale(4, RoundingMode.HALF_UP);
        BigDecimal reserved = account.getReservedBalance().setScale(4, RoundingMode.HALF_UP);
        BigDecimal totalEquity = cash.add(reserved).add(holdingsValInr).setScale(4, RoundingMode.HALF_UP);
        BigDecimal realized = account.getRealizedPnl().setScale(4, RoundingMode.HALF_UP);
        BigDecimal totalPnl = realized.add(unrealizedInr).setScale(4, RoundingMode.HALF_UP);
        BigDecimal netCashflow = computeDayExternalCashflow(account.getId(), account.getUserId(), snapshotDate);

        BigDecimal dailyReturnPct = snapshotRepository
                .findFirstByAccountIdAndSnapshotDateBeforeOrderBySnapshotDateDesc(account.getId(), snapshotDate)
                .map(prev -> PortfolioReturnCalculator.calculatePeriodReturnPct(prev.getTotalEquity(), totalEquity, netCashflow))
                .orElse(null);

        Optional<DailySnapshot> existing = snapshotRepository.findByAccountIdAndSnapshotDate(account.getId(), snapshotDate);
        DailySnapshot snap;
        if (existing.isPresent()) {
            snap = existing.get();
            createdFlag[0] = false;
        } else {
            snap = new DailySnapshot();
            snap.setUserId(account.getUserId());
            snap.setAccountId(account.getId());
            snap.setSnapshotDate(snapshotDate);
            createdFlag[0] = true;
        }

        snap.setTotalEquity(totalEquity);
        snap.setCashBalance(cash);
        snap.setReservedCash(reserved);
        snap.setInvestedValue(investedInr.setScale(4, RoundingMode.HALF_UP));
        snap.setHoldingsValue(holdingsValInr.setScale(4, RoundingMode.HALF_UP));
        snap.setUnrealizedPnl(unrealizedInr.setScale(4, RoundingMode.HALF_UP));
        snap.setRealizedPnl(realized);
        snap.setTotalPnl(totalPnl);
        snap.setNetCashflowInr(netCashflow);
        snap.setDailyReturnPct(dailyReturnPct);
        snap.setValuationSource(valuationSource);
        snap.setReconstructed(false);
        snap.setMissingPriceCount(missingPrices);

        return snapshotRepository.save(snap);
    }

    private BigDecimal computeDayExternalCashflow(UUID accountId, UUID userId, LocalDate dateIst) {
        List<LedgerEntry> entries = ledgerEntryRepository
                .findByAccountIdAndUserIdAndReferenceTypeInOrderByCreatedAtAsc(accountId, userId, EXTERNAL_CASHFLOW_REF_TYPES);
        BigDecimal net = BigDecimal.ZERO;
        for (LedgerEntry e : entries) {
            if (!"CASH_AVAILABLE".equalsIgnoreCase(e.getLedgerAccount())) continue;
            LocalDate entryDate = e.getCreatedAt().atZone(REPORTING_ZONE).toLocalDate();
            if (!entryDate.equals(dateIst)) continue;
            if (e.getDirection() == LedgerDirection.DEBIT) {
                net = net.add(e.getAmount());
            } else {
                net = net.subtract(e.getAmount());
            }
        }
        return net.setScale(4, RoundingMode.HALF_UP);
    }

    public Map<UUID, MarketQuote> loadQuoteMap() {
        return quoteRepository.findAll().stream()
                .collect(Collectors.toMap(MarketQuote::getInstrumentId, Function.identity(), (a, b) -> a));
    }
}
