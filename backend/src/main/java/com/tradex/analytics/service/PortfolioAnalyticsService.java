package com.tradex.analytics.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.tradex.account.entity.TradingAccount;
import com.tradex.account.service.AccountService;
import com.tradex.analytics.dto.PortfolioAnalyticsDto.*;
import com.tradex.analytics.entity.DailySnapshot;
import com.tradex.analytics.repository.DailySnapshotRepository;
import com.tradex.analytics.service.PortfolioReturnCalculator.CashflowPoint;
import com.tradex.analytics.service.PortfolioReturnCalculator.TwrResult;
import com.tradex.analytics.service.PortfolioReturnCalculator.ValuationPoint;
import com.tradex.analytics.service.PortfolioReturnCalculator.XirrResult;
import com.tradex.common.enums.LedgerDirection;
import com.tradex.common.exception.TradeXException;
import com.tradex.currency.service.CurrencyConversionService;
import com.tradex.instrument.entity.Instrument;
import com.tradex.instrument.repository.InstrumentRepository;
import com.tradex.ledger.entity.LedgerEntry;
import com.tradex.ledger.repository.LedgerEntryRepository;
import com.tradex.market.entity.MarketQuote;
import com.tradex.market.entity.OhlcvCandle;
import com.tradex.market.repository.MarketQuoteRepository;
import com.tradex.market.repository.OhlcvCandleRepository;
import com.tradex.market.service.MarketDataCacheService;
import com.tradex.order.entity.Trade;
import com.tradex.order.repository.TradeRepository;
import com.tradex.portfolio.entity.Holding;
import com.tradex.portfolio.repository.HoldingRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * TradeX v1.3.0 Phase 3 — Advanced Portfolio Analytics Service.
 *
 * <p>Batch-loads instruments and quotes to prevent N+1 queries.
 * Uses user+account scoped fail-open Redis cache keys.
 * All monetary arithmetic uses BigDecimal with explicit scale and RoundingMode.HALF_UP.
 */
@Service
public class PortfolioAnalyticsService {

    private static final String DISCLAIMER =
            "Paper-trading analytics computed from virtual positions and ledger entries. " +
            "Crypto spot quotes use Coinbase public API (LIVE); NSE/BSE/US equities and indices are SIMULATED. " +
            "Educational analysis only — not financial advice.";

    private static final Set<String> ALLOWED_PERIODS = Set.of("TODAY", "1W", "1M", "3M", "6M", "1Y", "ALL");
    private static final int MAX_HISTORY_DAYS = 365 * 5;
    private static final int MAX_HISTORY_LIMIT = 1826;
    private static final List<String> BENCHMARK_SYMBOLS = List.of("NIFTY50", "SENSEX", "SPX", "IXIC", "DJI");
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    private final AccountService accountService;
    private final HoldingRepository holdingRepository;
    private final InstrumentRepository instrumentRepository;
    private final MarketQuoteRepository quoteRepository;
    private final OhlcvCandleRepository candleRepository;
    private final TradeRepository tradeRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final DailySnapshotRepository snapshotRepository;
    private final CurrencyConversionService fxService;
    private final MarketDataCacheService cacheService;

    public PortfolioAnalyticsService(
            AccountService accountService,
            HoldingRepository holdingRepository,
            InstrumentRepository instrumentRepository,
            MarketQuoteRepository quoteRepository,
            OhlcvCandleRepository candleRepository,
            TradeRepository tradeRepository,
            LedgerEntryRepository ledgerEntryRepository,
            DailySnapshotRepository snapshotRepository,
            CurrencyConversionService fxService,
            MarketDataCacheService cacheService) {
        this.accountService = accountService;
        this.holdingRepository = holdingRepository;
        this.instrumentRepository = instrumentRepository;
        this.quoteRepository = quoteRepository;
        this.candleRepository = candleRepository;
        this.tradeRepository = tradeRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.snapshotRepository = snapshotRepository;
        this.fxService = fxService;
        this.cacheService = cacheService;
    }

    @Transactional(readOnly = true)
    public PortfolioSummaryAnalyticsDto getSummary(UUID userId) {
        TradingAccount account = accountService.getAccountEntity(userId);
        String key = cacheService.namespaceKey("pa_summary", userId.toString(), account.getId().toString(), "inr", "latest");
        return cacheService.getOrLoad(key, new TypeReference<PortfolioSummaryAnalyticsDto>() {},
                cacheService.getQuoteTtl(), () -> buildSummary(userId, account));
    }

    private PortfolioSummaryAnalyticsDto buildSummary(UUID userId, TradingAccount account) {
        List<EnrichedHolding> enriched = loadEnrichedHoldings(userId, account.getId());
        BigDecimal investedInr = BigDecimal.ZERO;
        BigDecimal holdingsValInr = BigDecimal.ZERO;
        BigDecimal unrealizedInr = BigDecimal.ZERO;
        int missingPrices = 0;
        boolean hasLive = false;
        boolean hasSim = false;

        for (EnrichedHolding eh : enriched) {
            if (eh.holding.getQuantity().compareTo(BigDecimal.ZERO) <= 0) continue;
            investedInr = investedInr.add(eh.costBasisInr);
            holdingsValInr = holdingsValInr.add(eh.marketValueInr);
            unrealizedInr = unrealizedInr.add(eh.unrealizedPnlInr);
            if (eh.missingPrice) missingPrices++;
            if ("LIVE".equalsIgnoreCase(eh.freshness)) hasLive = true;
            else if (!"UNAVAILABLE".equalsIgnoreCase(eh.freshness)) hasSim = true;
        }

        BigDecimal cash = account.getAvailableBalance().setScale(4, RoundingMode.HALF_UP);
        BigDecimal reserved = account.getReservedBalance().setScale(4, RoundingMode.HALF_UP);
        BigDecimal totalEquity = cash.add(reserved).add(holdingsValInr).setScale(4, RoundingMode.HALF_UP);
        BigDecimal realized = account.getRealizedPnl().setScale(4, RoundingMode.HALF_UP);
        BigDecimal totalPnl = realized.add(unrealizedInr).setScale(4, RoundingMode.HALF_UP);
        BigDecimal totalReturnPct = account.getInitialCapital().compareTo(BigDecimal.ZERO) > 0
                ? totalEquity.subtract(account.getInitialCapital())
                    .multiply(ONE_HUNDRED)
                    .divide(account.getInitialCapital(), 4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        List<Trade> trades = tradeRepository.findByAccountIdAndUserIdOrderByExecutedAtAsc(account.getId(), userId);
        BigDecimal totalCharges = trades.stream()
                .map(Trade::getTotalChargesInr)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(4, RoundingMode.HALF_UP);

        int snapshotCount = snapshotRepository.findByAccountIdAndUserIdOrderBySnapshotDateAsc(account.getId(), userId).size();

        String valuationSource = !hasLive && !hasSim
                ? (missingPrices > 0 ? "COST_BASIS_FALLBACK" : "CASH_ONLY")
                : (hasLive && hasSim ? "LIVE_MIXED" : (hasLive ? "LIVE" : "SIMULATED_ONLY"));
        String freshness = hasLive && !hasSim ? "LIVE" : (hasSim ? "SIMULATED" : "CASH_ONLY");

        return new PortfolioSummaryAnalyticsDto(
                account.getAccountNumber(),
                account.getBaseCurrency(),
                account.getInitialCapital().setScale(4, RoundingMode.HALF_UP),
                totalEquity,
                cash,
                reserved,
                investedInr.setScale(4, RoundingMode.HALF_UP),
                holdingsValInr.setScale(4, RoundingMode.HALF_UP),
                realized,
                unrealizedInr.setScale(4, RoundingMode.HALF_UP),
                totalPnl,
                totalReturnPct,
                totalCharges,
                (int) enriched.stream().filter(h -> h.holding.getQuantity().compareTo(BigDecimal.ZERO) > 0).count(),
                snapshotCount,
                missingPrices,
                valuationSource,
                freshness,
                Instant.now(),
                DISCLAIMER
        );
    }

    @Transactional(readOnly = true)
    public PortfolioPerformanceResponseDto getPerformance(UUID userId, String periodRaw) {
        String period = normalizePeriod(periodRaw);
        TradingAccount account = accountService.getAccountEntity(userId);
        PortfolioSummaryAnalyticsDto summary = buildSummary(userId, account);
        List<DailySnapshot> snapshots = snapshotRepository.findByAccountIdAndUserIdOrderBySnapshotDateAsc(account.getId(), userId);
        PeriodReturnDto selected = computePeriodReturn(period, snapshots);

        List<Trade> trades = tradeRepository.findByAccountIdAndUserIdOrderByExecutedAtAsc(account.getId(), userId);
        List<Trade> closedSells = trades.stream()
                .filter(t -> t.getRealizedPnlInr().compareTo(BigDecimal.ZERO) != 0)
                .toList();
        long wins = closedSells.stream().filter(t -> t.getRealizedPnlInr().compareTo(BigDecimal.ZERO) > 0).count();
        long losses = closedSells.stream().filter(t -> t.getRealizedPnlInr().compareTo(BigDecimal.ZERO) < 0).count();
        BigDecimal winRate = closedSells.isEmpty() ? null
                : BigDecimal.valueOf(wins).multiply(ONE_HUNDRED)
                    .divide(BigDecimal.valueOf(closedSells.size()), 2, RoundingMode.HALF_UP);

        Map<String, Object> tradeStats = new LinkedHashMap<>();
        tradeStats.put("totalTrades", trades.size());
        tradeStats.put("closedTrades", closedSells.size());
        tradeStats.put("winningTrades", wins);
        tradeStats.put("losingTrades", losses);
        tradeStats.put("winRatePct", winRate);
        tradeStats.put("totalChargesInr", summary.totalChargesInr());

        return new PortfolioPerformanceResponseDto(summary, selected, tradeStats, Instant.now());
    }

    @Transactional(readOnly = true)
    public PortfolioHistoryResponseDto getHistory(UUID userId, LocalDate from, LocalDate to, int limit) {
        TradingAccount account = accountService.getAccountEntity(userId);
        LocalDate todayIst = LocalDate.now(DailySnapshotService.REPORTING_ZONE);
        LocalDate end = (to != null) ? to : todayIst;
        LocalDate start = (from != null) ? from : end.minusYears(1);

        if (start.isAfter(end)) {
            throw new TradeXException("Start date cannot be after end date.", HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE");
        }
        if (ChronoUnit.DAYS.between(start, end) > MAX_HISTORY_DAYS) {
            throw new TradeXException("Date range exceeds maximum allowed window of 5 years.", HttpStatus.BAD_REQUEST, "DATE_RANGE_TOO_LARGE");
        }

        int safeLimit = Math.max(1, Math.min(limit, MAX_HISTORY_LIMIT));
        List<DailySnapshot> snapshots = snapshotRepository
                .findByAccountIdAndUserIdAndSnapshotDateBetweenOrderBySnapshotDateAsc(
                        account.getId(), userId, start, end, PageRequest.of(0, safeLimit));

        if (snapshots.isEmpty()) {
            return new PortfolioHistoryResponseDto(
                    "INSUFFICIENT_DATA", start, end, DailySnapshotService.REPORTING_ZONE.getId(), 0,
                    "No daily portfolio snapshots exist in this date range yet. Snapshots are captured daily at 16:15 IST or via manual snapshot capture. Historical values are never fabricated.",
                    List.of(), Instant.now()
            );
        }

        List<PortfolioSnapshotPointDto> points = snapshots.stream()
                .map(s -> new PortfolioSnapshotPointDto(
                        s.getSnapshotDate(),
                        s.getTotalEquity(),
                        s.getCashBalance(),
                        s.getReservedCash(),
                        s.getHoldingsValue(),
                        s.getInvestedValue(),
                        s.getRealizedPnl(),
                        s.getUnrealizedPnl(),
                        s.getTotalPnl(),
                        s.getNetCashflowInr(),
                        s.getDailyReturnPct(),
                        s.getValuationSource(),
                        s.isReconstructed(),
                        s.getMissingPriceCount()
                )).toList();

        return new PortfolioHistoryResponseDto(
                points.size() >= 2 ? "OK" : "INSUFFICIENT_DATA",
                start, end, DailySnapshotService.REPORTING_ZONE.getId(), points.size(),
                points.size() >= 2
                        ? "Verified daily account snapshots (Asia/Kolkata)."
                        : "Only 1 snapshot exists. At least 2 daily snapshots are required for a historical return curve.",
                points, Instant.now()
        );
    }

    @Transactional(readOnly = true)
    public PortfolioReturnsDto getReturns(UUID userId) {
        TradingAccount account = accountService.getAccountEntity(userId);
        List<DailySnapshot> snapshots = snapshotRepository.findByAccountIdAndUserIdOrderBySnapshotDateAsc(account.getId(), userId);

        List<ValuationPoint> valPoints = snapshots.stream()
                .map(s -> new ValuationPoint(s.getSnapshotDate(), s.getTotalEquity(), s.getNetCashflowInr()))
                .toList();
        TwrResult twr = PortfolioReturnCalculator.calculateTwr(valPoints);
        List<MonthlyReturnPointDto> monthlyTwr = computeMonthlyTwr(snapshots);

        // Build investor-perspective external cashflows strictly from ledger_entries
        List<LedgerEntry> extEntries = ledgerEntryRepository
                .findByAccountIdAndUserIdAndReferenceTypeInOrderByCreatedAtAsc(
                        account.getId(), userId, DailySnapshotService.EXTERNAL_CASHFLOW_REF_TYPES);

        List<CashflowPoint> cashflows = new ArrayList<>();
        for (LedgerEntry e : extEntries) {
            if (!"CASH_AVAILABLE".equalsIgnoreCase(e.getLedgerAccount())) continue;
            LocalDate d = e.getCreatedAt().atZone(DailySnapshotService.REPORTING_ZONE).toLocalDate();
            // Investor perspective: deposit into account (CASH DEBIT) is negative outflow from investor
            BigDecimal investorAmount = (e.getDirection() == LedgerDirection.DEBIT)
                    ? e.getAmount().negate()
                    : e.getAmount();
            cashflows.add(new CashflowPoint(d, investorAmount));
        }

        int extCount = cashflows.size();
        PortfolioSummaryAnalyticsDto summary = buildSummary(userId, account);
        LocalDate todayIst = LocalDate.now(DailySnapshotService.REPORTING_ZONE);
        if (!cashflows.isEmpty()) {
            cashflows.add(new CashflowPoint(todayIst, summary.totalEquityInr()));
        }

        XirrResult xirr = PortfolioReturnCalculator.calculateXirr(cashflows);

        List<PeriodReturnDto> periodReturns = List.of("TODAY", "1W", "1M", "3M", "6M", "1Y", "ALL").stream()
                .map(p -> computePeriodReturn(p, snapshots))
                .toList();

        return new PortfolioReturnsDto(
                twr.status(),
                twr.cumulativeTwrPct(),
                twr.annualizedTwrPct(),
                monthlyTwr,
                "Geometric linking of daily sub-period returns: r_i = (V_i - V_{i-1} - CF_i) / V_{i-1}. Internal trades excluded.",
                xirr.status(),
                xirr.xirrPct(),
                extCount,
                "Newton-Raphson with bounded bisection fallback (tol=1e-9, max 100 iters, actual/365 day count). Investor sign convention.",
                "Only INITIAL_DEPOSIT and ACCOUNT_RESET ledger entries on CASH_AVAILABLE are treated as external cashflows. Internal buys/sells/fees are excluded.",
                periodReturns,
                Instant.now()
        );
    }

    @Transactional(readOnly = true)
    public AllocationResponseDto getAllocation(UUID userId) {
        TradingAccount account = accountService.getAccountEntity(userId);
        List<EnrichedHolding> enriched = loadEnrichedHoldings(userId, account.getId());
        BigDecimal totalCash = account.getAvailableBalance().add(account.getReservedBalance()).setScale(4, RoundingMode.HALF_UP);
        BigDecimal holdingsValue = enriched.stream()
                .filter(h -> h.holding.getQuantity().compareTo(BigDecimal.ZERO) > 0)
                .map(h -> h.marketValueInr)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(4, RoundingMode.HALF_UP);
        BigDecimal totalPortfolio = totalCash.add(holdingsValue).setScale(4, RoundingMode.HALF_UP);

        if (totalPortfolio.compareTo(BigDecimal.ZERO) <= 0) {
            return new AllocationResponseDto(
                    "EMPTY", BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                    List.of(), List.of(), List.of(), List.of(),
                    "Portfolio value is zero.", Instant.now()
            );
        }

        List<EnrichedHolding> active = enriched.stream()
                .filter(h -> h.holding.getQuantity().compareTo(BigDecimal.ZERO) > 0)
                .toList();

        List<AllocationBucketDto> byAssetClass = aggregateBuckets(active, h -> h.assetClassCode, h -> h.assetClassCode, totalPortfolio);
        if (totalCash.compareTo(BigDecimal.ZERO) > 0) {
            List<AllocationBucketDto> withCash = new ArrayList<>(byAssetClass);
            withCash.add(new AllocationBucketDto(
                    "CASH", "Cash (Available + Reserved)", totalCash, totalCash,
                    pctOf(totalCash, totalPortfolio), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, 0
            ));
            withCash.sort(Comparator.comparing(AllocationBucketDto::marketValueInr).reversed());
            byAssetClass = withCash;
        }

        List<AllocationBucketDto> byExchange = aggregateBuckets(active, h -> h.exchangeCode, h -> h.exchangeCode, totalPortfolio);
        List<AllocationBucketDto> bySector = aggregateBuckets(active, h -> h.sector, h -> h.sector, totalPortfolio);
        List<AllocationBucketDto> byInstrument = active.stream()
                .map(h -> new AllocationBucketDto(
                        h.exchangeCode + ":" + h.symbol,
                        h.symbol + " (" + h.exchangeCode + ")",
                        h.marketValueInr,
                        h.costBasisInr,
                        pctOf(h.marketValueInr, totalPortfolio),
                        h.unrealizedPnlInr,
                        h.realizedPnlInr,
                        returnPct(h.unrealizedPnlInr, h.costBasisInr),
                        1
                ))
                .sorted(Comparator.comparing(AllocationBucketDto::marketValueInr).reversed())
                .toList();

        BigDecimal sumPct = byAssetClass.stream()
                .map(AllocationBucketDto::allocationPct)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        return new AllocationResponseDto(
                "OK", totalPortfolio, holdingsValue, totalCash, sumPct,
                byAssetClass, byExchange, bySector, byInstrument,
                "Asset class percentages include cash and reconcile to ~100.00% (minor rounding tolerance ±0.05%). Unknown sectors are labeled UNCLASSIFIED.",
                Instant.now()
        );
    }

    @Transactional(readOnly = true)
    public AttributionResponseDto getAttribution(UUID userId) {
        TradingAccount account = accountService.getAccountEntity(userId);
        List<EnrichedHolding> enriched = loadEnrichedHoldings(userId, account.getId());
        List<Trade> trades = tradeRepository.findByAccountIdAndUserIdOrderByExecutedAtAsc(account.getId(), userId);
        BigDecimal totalCharges = trades.stream()
                .map(Trade::getTotalChargesInr)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(4, RoundingMode.HALF_UP);

        BigDecimal equityBasis = account.getInitialCapital().compareTo(BigDecimal.ZERO) > 0
                ? account.getInitialCapital() : BigDecimal.ONE;

        BigDecimal unrealizedSum = enriched.stream().map(h -> h.unrealizedPnlInr).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal portfolioTotalPnl = account.getRealizedPnl().add(unrealizedSum).setScale(4, RoundingMode.HALF_UP);

        List<AttributionItemDto> byInstrument = enriched.stream()
                .map(h -> {
                    BigDecimal totalPnl = h.unrealizedPnlInr.add(h.realizedPnlInr).setScale(4, RoundingMode.HALF_UP);
                    BigDecimal holdingRet = returnPct(h.unrealizedPnlInr, h.costBasisInr);
                    BigDecimal contribPct = pctOf4(totalPnl, equityBasis);
                    BigDecimal weightPct = pctOf(h.marketValueInr, equityBasis);
                    return new AttributionItemDto(
                            h.exchangeCode + ":" + h.symbol,
                            h.symbol,
                            h.exchangeCode,
                            h.sector,
                            h.assetClassCode,
                            h.costBasisInr,
                            h.marketValueInr,
                            h.unrealizedPnlInr,
                            h.realizedPnlInr,
                            totalPnl,
                            holdingRet,
                            contribPct,
                            weightPct
                    );
                })
                .sorted(Comparator.comparing(AttributionItemDto::totalPnlInr).reversed())
                .toList();

        if (byInstrument.isEmpty()) {
            return new AttributionResponseDto(
                    "EMPTY", equityBasis, portfolioTotalPnl, BigDecimal.ZERO, totalCharges,
                    portfolioTotalPnl, "No holdings exist to attribute P&L.",
                    List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Instant.now()
            );
        }

        BigDecimal attributedTotal = byInstrument.stream()
                .map(AttributionItemDto::totalPnlInr)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(4, RoundingMode.HALF_UP);
        BigDecimal diff = portfolioTotalPnl.subtract(attributedTotal).setScale(4, RoundingMode.HALF_UP);

        List<AttributionItemDto> topPos = byInstrument.stream()
                .filter(i -> i.totalPnlInr().compareTo(BigDecimal.ZERO) > 0)
                .limit(5).toList();
        List<AttributionItemDto> topNeg = byInstrument.stream()
                .filter(i -> i.totalPnlInr().compareTo(BigDecimal.ZERO) < 0)
                .sorted(Comparator.comparing(AttributionItemDto::totalPnlInr))
                .limit(5).toList();

        return new AttributionResponseDto(
                "OK",
                equityBasis,
                portfolioTotalPnl,
                attributedTotal,
                totalCharges,
                diff,
                "Contribution to portfolio return is computed against initial capital. Any reconciliation difference reflects account resets, closed positions removed from holdings, or transaction charges.",
                topPos,
                topNeg,
                byInstrument,
                aggregateAttribution(byInstrument, AttributionItemDto::sector),
                aggregateAttribution(byInstrument, AttributionItemDto::exchangeCode),
                aggregateAttribution(byInstrument, AttributionItemDto::assetClassCode),
                Instant.now()
        );
    }

    @Transactional(readOnly = true)
    public BenchmarkComparisonResponseDto getBenchmarks(UUID userId, String periodRaw) {
        String period = normalizePeriod(periodRaw);
        TradingAccount account = accountService.getAccountEntity(userId);
        List<DailySnapshot> snapshots = snapshotRepository.findByAccountIdAndUserIdOrderBySnapshotDateAsc(account.getId(), userId);
        LocalDate end = LocalDate.now(DailySnapshotService.REPORTING_ZONE);
        LocalDate start = startDateForPeriod(period, end, snapshots);

        List<DailySnapshot> filteredSnaps = snapshots.stream()
                .filter(s -> !s.getSnapshotDate().isBefore(start) && !s.getSnapshotDate().isAfter(end))
                .toList();

        List<BenchmarkPointDto> portfolioSeries = new ArrayList<>();
        String portfolioStatus = "INSUFFICIENT_DATA";
        BigDecimal portfolioReturnPct = null;
        if (filteredSnaps.size() >= 2 && filteredSnaps.get(0).getTotalEquity().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal base = filteredSnaps.get(0).getTotalEquity();
            for (DailySnapshot s : filteredSnaps) {
                BigDecimal idx = s.getTotalEquity().multiply(ONE_HUNDRED).divide(base, 4, RoundingMode.HALF_UP);
                BigDecimal ret = idx.subtract(ONE_HUNDRED).setScale(4, RoundingMode.HALF_UP);
                portfolioSeries.add(new BenchmarkPointDto(s.getSnapshotDate(), s.getTotalEquity(), idx, ret));
            }
            portfolioReturnPct = portfolioSeries.get(portfolioSeries.size() - 1).returnPct();
            portfolioStatus = "OK";
        }

        List<Instrument> allInstruments = instrumentRepository.findAll();
        Map<String, Instrument> benchmarkMap = allInstruments.stream()
                .filter(i -> BENCHMARK_SYMBOLS.contains(i.getSymbol().toUpperCase()))
                .collect(Collectors.toMap(i -> i.getSymbol().toUpperCase(), Function.identity(), (a, b) -> a));
        Map<UUID, MarketQuote> quoteMap = quoteRepository.findAll().stream()
                .collect(Collectors.toMap(MarketQuote::getInstrumentId, Function.identity(), (a, b) -> a));

        List<BenchmarkSeriesDto> benchmarks = new ArrayList<>();
        for (String sym : BENCHMARK_SYMBOLS) {
            Instrument inst = benchmarkMap.get(sym);
            if (inst == null) {
                benchmarks.add(new BenchmarkSeriesDto(sym, sym, "UNAVAILABLE", "INR", "UNAVAILABLE", "UNAVAILABLE",
                        "UNAVAILABLE", null, "Benchmark instrument not seeded.", List.of()));
                continue;
            }
            List<OhlcvCandle> candles = candleRepository.findByInstrumentIdAndTimeframeOrderByOpenTimeAsc(inst.getId(), "1D");
            List<OhlcvCandle> windowCandles = "ALL".equals(period)
                    ? candles
                    : candles.stream()
                            .filter(c -> {
                                LocalDate d = c.getOpenTime().atZone(DailySnapshotService.REPORTING_ZONE).toLocalDate();
                                return !d.isBefore(start) && !d.isAfter(end);
                            })
                            .toList();
            if (windowCandles.size() < 2) {
                MarketQuote q = quoteMap.get(inst.getId());
                benchmarks.add(new BenchmarkSeriesDto(
                        inst.getSymbol(), inst.getDisplayName(), inst.getExchangeCode(), inst.getCurrency(),
                        candles.isEmpty() ? "UNAVAILABLE" : candles.get(0).getSource(),
                        q != null ? q.getFreshness() : "SIMULATED",
                        "INSUFFICIENT_DATA", null,
                        "Insufficient historical candles inside the requested window.", List.of()
                ));
                continue;
            }
            BigDecimal base = windowCandles.get(0).getClosePrice();
            List<BenchmarkPointDto> pts = new ArrayList<>();
            for (OhlcvCandle c : windowCandles) {
                LocalDate d = c.getOpenTime().atZone(DailySnapshotService.REPORTING_ZONE).toLocalDate();
                BigDecimal idx = base.compareTo(BigDecimal.ZERO) > 0
                        ? c.getClosePrice().multiply(ONE_HUNDRED).divide(base, 4, RoundingMode.HALF_UP)
                        : ONE_HUNDRED;
                pts.add(new BenchmarkPointDto(d, c.getClosePrice(), idx, idx.subtract(ONE_HUNDRED).setScale(4, RoundingMode.HALF_UP)));
            }
            MarketQuote q = quoteMap.get(inst.getId());
            benchmarks.add(new BenchmarkSeriesDto(
                    inst.getSymbol(), inst.getDisplayName(), inst.getExchangeCode(), inst.getCurrency(),
                    windowCandles.get(0).getSource(),
                    q != null ? q.getFreshness() : "SIMULATED",
                    "OK",
                    pts.get(pts.size() - 1).returnPct(),
                    "Historical series uses " + windowCandles.get(0).getSource() + " daily candles (base 100).",
                    pts
            ));
        }

        return new BenchmarkComparisonResponseDto(
                period, portfolioStatus, portfolioReturnPct,
                "Benchmark series use TradeX SIMULATED_HISTORICAL 1D candles (never presented as live exchange history). Portfolio line requires >= 2 daily snapshots.",
                portfolioSeries, benchmarks, Instant.now()
        );
    }

    private PeriodReturnDto computePeriodReturn(String period, List<DailySnapshot> allSnapshots) {
        if (allSnapshots.size() < 2) {
            return new PeriodReturnDto(period, "INSUFFICIENT_DATA", null, null, null, null, null, null, null, null,
                    "At least 2 daily snapshots are required for period return calculation.");
        }
        LocalDate end = allSnapshots.get(allSnapshots.size() - 1).getSnapshotDate();
        LocalDate targetStart = startDateForPeriod(period, end, allSnapshots);
        List<DailySnapshot> slice = allSnapshots.stream()
                .filter(s -> !s.getSnapshotDate().isBefore(targetStart))
                .toList();
        if (slice.size() < 2) {
            return new PeriodReturnDto(period, "INSUFFICIENT_DATA", targetStart, end, null, null, null, null, null, null,
                    "Fewer than 2 snapshots exist inside the " + period + " window.");
        }
        DailySnapshot first = slice.get(0);
        DailySnapshot last = slice.get(slice.size() - 1);
        BigDecimal netCf = slice.subList(1, slice.size()).stream()
                .map(DailySnapshot::getNetCashflowInr)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal absPnl = last.getTotalEquity().subtract(first.getTotalEquity()).subtract(netCf).setScale(4, RoundingMode.HALF_UP);
        BigDecimal simpleRet = PortfolioReturnCalculator.calculatePeriodReturnPct(first.getTotalEquity(), last.getTotalEquity(), netCf);
        TwrResult twr = PortfolioReturnCalculator.calculateTwr(
                slice.stream().map(s -> new ValuationPoint(s.getSnapshotDate(), s.getTotalEquity(), s.getNetCashflowInr())).toList()
        );
        return new PeriodReturnDto(
                period, twr.status(), first.getSnapshotDate(), last.getSnapshotDate(),
                first.getTotalEquity(), last.getTotalEquity(), netCf, absPnl, simpleRet, twr.cumulativeTwrPct(), twr.reason()
        );
    }

    private List<MonthlyReturnPointDto> computeMonthlyTwr(List<DailySnapshot> snapshots) {
        if (snapshots.size() < 2) return List.of();
        Map<YearMonth, List<DailySnapshot>> byMonth = snapshots.stream()
                .collect(Collectors.groupingBy(s -> YearMonth.from(s.getSnapshotDate()), TreeMap::new, Collectors.toList()));
        List<MonthlyReturnPointDto> out = new ArrayList<>();
        for (var entry : byMonth.entrySet()) {
            List<DailySnapshot> mSnaps = entry.getValue();
            if (mSnaps.size() < 2) continue;
            TwrResult r = PortfolioReturnCalculator.calculateTwr(
                    mSnaps.stream().map(s -> new ValuationPoint(s.getSnapshotDate(), s.getTotalEquity(), s.getNetCashflowInr())).toList()
            );
            if ("OK".equals(r.status()) && r.cumulativeTwrPct() != null) {
                out.add(new MonthlyReturnPointDto(entry.getKey().toString(), r.cumulativeTwrPct(), mSnaps.size()));
            }
        }
        return out;
    }

    private List<EnrichedHolding> loadEnrichedHoldings(UUID userId, UUID accountId) {
        List<Holding> holdings = holdingRepository.findByUserIdAndAccountIdOrderBySymbolAsc(userId, accountId);
        if (holdings.isEmpty()) return List.of();

        Map<UUID, Instrument> instMap = instrumentRepository.findAll().stream()
                .collect(Collectors.toMap(Instrument::getId, Function.identity(), (a, b) -> a));
        Map<UUID, MarketQuote> quoteMap = quoteRepository.findAll().stream()
                .collect(Collectors.toMap(MarketQuote::getInstrumentId, Function.identity(), (a, b) -> a));

        List<EnrichedHolding> out = new ArrayList<>(holdings.size());
        for (Holding h : holdings) {
            Instrument inst = instMap.get(h.getInstrumentId());
            MarketQuote q = quoteMap.get(h.getInstrumentId());
            boolean missing = (q == null || q.getLastPrice() == null);
            BigDecimal ltp = missing ? h.getAvgBuyPrice() : q.getLastPrice();
            BigDecimal fxRate = fxService.getRateToInr(h.getCurrency());
            BigDecimal mvInr = ltp.multiply(h.getQuantity()).multiply(fxRate).setScale(4, RoundingMode.HALF_UP);
            BigDecimal costInr = h.getInvestedAmountInr().setScale(4, RoundingMode.HALF_UP);
            BigDecimal unreal = mvInr.subtract(costInr).setScale(4, RoundingMode.HALF_UP);
            String sector = (inst != null && inst.getSector() != null && !inst.getSector().isBlank())
                    ? inst.getSector() : "UNCLASSIFIED";
            String assetClass = (inst != null && inst.getAssetClassCode() != null && !inst.getAssetClassCode().isBlank())
                    ? inst.getAssetClassCode() : "UNCLASSIFIED";
            String freshness = q != null ? q.getFreshness() : "UNAVAILABLE";
            out.add(new EnrichedHolding(h, h.getSymbol(), h.getExchangeCode(), sector, assetClass,
                    costInr, mvInr, unreal, h.getRealizedPnlInr().setScale(4, RoundingMode.HALF_UP), missing, freshness));
        }
        return out;
    }

    private List<AllocationBucketDto> aggregateBuckets(
            List<EnrichedHolding> items,
            Function<EnrichedHolding, String> keyFn,
            Function<EnrichedHolding, String> labelFn,
            BigDecimal totalPortfolio) {
        Map<String, List<EnrichedHolding>> grouped = items.stream().collect(Collectors.groupingBy(keyFn));
        List<AllocationBucketDto> out = new ArrayList<>();
        for (var e : grouped.entrySet()) {
            BigDecimal mv = e.getValue().stream().map(h -> h.marketValueInr).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(4, RoundingMode.HALF_UP);
            BigDecimal cost = e.getValue().stream().map(h -> h.costBasisInr).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(4, RoundingMode.HALF_UP);
            BigDecimal unreal = e.getValue().stream().map(h -> h.unrealizedPnlInr).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(4, RoundingMode.HALF_UP);
            BigDecimal real = e.getValue().stream().map(h -> h.realizedPnlInr).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(4, RoundingMode.HALF_UP);
            out.add(new AllocationBucketDto(
                    e.getKey(), labelFn.apply(e.getValue().get(0)),
                    mv, cost, pctOf(mv, totalPortfolio), unreal, real, returnPct(unreal, cost), e.getValue().size()
            ));
        }
        out.sort(Comparator.comparing(AllocationBucketDto::marketValueInr).reversed());
        return out;
    }

    private List<AttributionItemDto> aggregateAttribution(List<AttributionItemDto> items, Function<AttributionItemDto, String> keyFn) {
        Map<String, List<AttributionItemDto>> grouped = items.stream().collect(Collectors.groupingBy(keyFn));
        List<AttributionItemDto> out = new ArrayList<>();
        for (var e : grouped.entrySet()) {
            BigDecimal cost = e.getValue().stream().map(AttributionItemDto::costBasisInr).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(4, RoundingMode.HALF_UP);
            BigDecimal mv = e.getValue().stream().map(AttributionItemDto::marketValueInr).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(4, RoundingMode.HALF_UP);
            BigDecimal unreal = e.getValue().stream().map(AttributionItemDto::unrealizedPnlInr).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(4, RoundingMode.HALF_UP);
            BigDecimal real = e.getValue().stream().map(AttributionItemDto::realizedPnlInr).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(4, RoundingMode.HALF_UP);
            BigDecimal total = unreal.add(real).setScale(4, RoundingMode.HALF_UP);
            BigDecimal contrib = e.getValue().stream().map(AttributionItemDto::portfolioContributionPct).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(4, RoundingMode.HALF_UP);
            BigDecimal weight = e.getValue().stream().map(AttributionItemDto::portfolioWeightPct).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
            out.add(new AttributionItemDto(
                    e.getKey(), e.getKey(), null, e.getKey(), e.getKey(),
                    cost, mv, unreal, real, total, returnPct(unreal, cost), contrib, weight
            ));
        }
        out.sort(Comparator.comparing(AttributionItemDto::totalPnlInr).reversed());
        return out;
    }

    private LocalDate startDateForPeriod(String period, LocalDate end, List<DailySnapshot> snapshots) {
        return switch (period) {
            case "TODAY" -> end.minusDays(1);
            case "1W" -> end.minusWeeks(1);
            case "1M" -> end.minusMonths(1);
            case "3M" -> end.minusMonths(3);
            case "6M" -> end.minusMonths(6);
            case "1Y" -> end.minusYears(1);
            default -> snapshots.isEmpty() ? end.minusYears(1) : snapshots.get(0).getSnapshotDate();
        };
    }

    private String normalizePeriod(String raw) {
        if (raw == null || raw.isBlank()) return "ALL";
        String p = raw.trim().toUpperCase();
        if (!ALLOWED_PERIODS.contains(p)) {
            throw new TradeXException("Invalid period: " + raw + ". Allowed: TODAY, 1W, 1M, 3M, 6M, 1Y, ALL.",
                    HttpStatus.BAD_REQUEST, "INVALID_PERIOD");
        }
        return p;
    }

    private BigDecimal pctOf(BigDecimal num, BigDecimal den) {
        if (den == null || den.compareTo(BigDecimal.ZERO) <= 0) return BigDecimal.ZERO;
        return num.multiply(ONE_HUNDRED).divide(den, 2, RoundingMode.HALF_UP);
    }

    private BigDecimal pctOf4(BigDecimal num, BigDecimal den) {
        if (den == null || den.compareTo(BigDecimal.ZERO) <= 0) return BigDecimal.ZERO;
        return num.multiply(ONE_HUNDRED).divide(den, 4, RoundingMode.HALF_UP);
    }

    private BigDecimal returnPct(BigDecimal pnl, BigDecimal cost) {
        if (cost == null || cost.compareTo(BigDecimal.ZERO) <= 0) return BigDecimal.ZERO;
        return pnl.multiply(ONE_HUNDRED).divide(cost, 2, RoundingMode.HALF_UP);
    }

    private record EnrichedHolding(
            Holding holding,
            String symbol,
            String exchangeCode,
            String sector,
            String assetClassCode,
            BigDecimal costBasisInr,
            BigDecimal marketValueInr,
            BigDecimal unrealizedPnlInr,
            BigDecimal realizedPnlInr,
            boolean missingPrice,
            String freshness
    ) {}
}
