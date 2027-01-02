package com.tradex.analytics.service;

import com.tradex.account.entity.TradingAccount;
import com.tradex.account.service.AccountService;
import com.tradex.analytics.dto.RiskAnalyticsDto.*;
import com.tradex.analytics.entity.DailySnapshot;
import com.tradex.analytics.repository.DailySnapshotRepository;
import com.tradex.analytics.service.RiskAnalyticsCalculator.*;
import com.tradex.common.exception.TradeXException;
import com.tradex.currency.service.CurrencyConversionService;
import com.tradex.instrument.entity.Instrument;
import com.tradex.instrument.repository.InstrumentRepository;
import com.tradex.market.entity.MarketQuote;
import com.tradex.market.entity.OhlcvCandle;
import com.tradex.market.repository.MarketQuoteRepository;
import com.tradex.market.repository.OhlcvCandleRepository;
import com.tradex.portfolio.entity.Holding;
import com.tradex.portfolio.repository.HoldingRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class RiskAnalyticsService {

    private static final Set<String> ALLOWED_PERIODS = Set.of("1M", "3M", "6M", "1Y", "ALL");
    private static final List<String> BENCHMARKS = List.of("NIFTY50", "SENSEX", "SPX", "IXIC", "DJI");
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final String DISCLAIMER =
            "Educational risk metrics for paper trading only — not financial advice or buy/sell recommendations. " +
            "Simulated equity and historical benchmark data are labeled explicitly.";

    private final AccountService accountService;
    private final DailySnapshotRepository snapshotRepository;
    private final HoldingRepository holdingRepository;
    private final InstrumentRepository instrumentRepository;
    private final MarketQuoteRepository quoteRepository;
    private final OhlcvCandleRepository candleRepository;
    private final CurrencyConversionService fxService;
    private final BigDecimal riskFreeRateAnnualPct;

    public RiskAnalyticsService(
            AccountService accountService,
            DailySnapshotRepository snapshotRepository,
            HoldingRepository holdingRepository,
            InstrumentRepository instrumentRepository,
            MarketQuoteRepository quoteRepository,
            OhlcvCandleRepository candleRepository,
            CurrencyConversionService fxService,
            @Value("${tradex.analytics.risk-free-rate-annual-pct:6.75}") BigDecimal riskFreeRateAnnualPct) {
        this.accountService = accountService;
        this.snapshotRepository = snapshotRepository;
        this.holdingRepository = holdingRepository;
        this.instrumentRepository = instrumentRepository;
        this.quoteRepository = quoteRepository;
        this.candleRepository = candleRepository;
        this.fxService = fxService;
        this.riskFreeRateAnnualPct = riskFreeRateAnnualPct;
    }

    @Transactional(readOnly = true)
    public RiskSummaryDto getSummary(UUID userId, String periodRaw) {
        String period = normalizePeriod(periodRaw);
        VolatilityDto vol = getVolatility(userId, period);
        DrawdownDto dd = getDrawdown(userId, period);
        RiskAdjustedReturnsDto ra = getSharpe(userId, period);
        ConcentrationDto conc = getConcentration(userId);
        ExposureDto exp = getExposure(userId);
        return new RiskSummaryDto(period, "DAILY_SNAPSHOTS_AND_LIVE_MIXED_QUOTES", vol, dd, ra, conc, exp, DISCLAIMER, Instant.now());
    }

    @Transactional(readOnly = true)
    public VolatilityDto getVolatility(UUID userId, String periodRaw) {
        String period = normalizePeriod(periodRaw);
        List<DatedEquity> pts = loadEquitySeries(userId, period);
        List<DatedReturn> returns = RiskAnalyticsCalculator.computeDailyReturns(pts);
        VolatilityStats stats = RiskAnalyticsCalculator.computeVolatility(returns);
        return new VolatilityDto(
                period, stats.status(), stats.observationCount(),
                stats.avgDailyReturnPct(), stats.dailyStdDevPct(), stats.annualizedVolatilityPct(),
                RiskAnalyticsCalculator.TRADING_DAYS_PER_YEAR,
                "Sample std dev of daily cashflow-adjusted returns × sqrt(252).",
                "VERIFIED_DAILY_SNAPSHOTS", stats.reason(), stats.rolling()
        );
    }

    @Transactional(readOnly = true)
    public DrawdownDto getDrawdown(UUID userId, String periodRaw) {
        String period = normalizePeriod(periodRaw);
        List<DatedEquity> pts = loadEquitySeries(userId, period);
        DrawdownStats stats = RiskAnalyticsCalculator.computeDrawdown(pts);
        return new DrawdownDto(
                period, stats.status(), stats.observationCount(),
                stats.runningPeak(), stats.currentDrawdownPct(), stats.maxDrawdownPct(),
                stats.maxDrawdownStart(), stats.maxDrawdownTrough(),
                stats.recoveryDate(), stats.recoveryDurationDays(),
                stats.reason(), stats.curve()
        );
    }

    @Transactional(readOnly = true)
    public RiskAdjustedReturnsDto getSharpe(UUID userId, String periodRaw) {
        String period = normalizePeriod(periodRaw);
        List<DatedEquity> pts = loadEquitySeries(userId, period);
        List<DatedReturn> returns = RiskAnalyticsCalculator.computeDailyReturns(pts);
        RatioStats stats = RiskAnalyticsCalculator.computeSharpeAndSortino(returns, riskFreeRateAnnualPct);
        return new RiskAdjustedReturnsDto(
                period, stats.sharpeStatus(), stats.sharpeRatio(),
                stats.sortinoStatus(), stats.sortinoRatio(),
                stats.annualizedReturnPct(), stats.annualizedVolPct(), stats.downsideDevPct(),
                riskFreeRateAnnualPct, returns.size(),
                "Sharpe = (Rp - Rf) / sigma; Sortino = (Rp - Rf) / downside_dev (252 trading-day annualization).",
                stats.reason()
        );
    }

    @Transactional(readOnly = true)
    public BetaResponseDto getBeta(UUID userId, String periodRaw) {
        String period = normalizePeriod(periodRaw);
        List<DatedEquity> pts = loadEquitySeries(userId, period);
        Map<LocalDate, Double> portReturns = RiskAnalyticsCalculator.computeDailyReturns(pts).stream()
                .collect(Collectors.toMap(DatedReturn::date, DatedReturn::returnRatio, (a, b) -> b));

        Map<String, Instrument> benchMap = instrumentRepository.findAll().stream()
                .filter(i -> BENCHMARKS.contains(i.getSymbol().toUpperCase()))
                .collect(Collectors.toMap(i -> i.getSymbol().toUpperCase(), Function.identity(), (a, b) -> a));
        Map<UUID, MarketQuote> quoteMap = quoteRepository.findAll().stream()
                .collect(Collectors.toMap(MarketQuote::getInstrumentId, Function.identity(), (a, b) -> a));

        List<BenchmarkBetaItemDto> items = new ArrayList<>();
        for (String sym : BENCHMARKS) {
            Instrument inst = benchMap.get(sym);
            if (inst == null) {
                items.add(new BenchmarkBetaItemDto(sym, sym, "UNAVAILABLE", "UNAVAILABLE", null, null, 0,
                        "UNAVAILABLE", "UNAVAILABLE", "Benchmark instrument not found."));
                continue;
            }
            List<OhlcvCandle> candles = candleRepository.findByInstrumentIdAndTimeframeOrderByOpenTimeAsc(inst.getId(), "1D");
            Map<LocalDate, Double> benchReturns = new HashMap<>();
            for (int i = 1; i < candles.size(); i++) {
                BigDecimal prev = candles.get(i - 1).getClosePrice();
                BigDecimal curr = candles.get(i).getClosePrice();
                if (prev.compareTo(BigDecimal.ZERO) > 0) {
                    LocalDate d = candles.get(i).getOpenTime().atZone(DailySnapshotService.REPORTING_ZONE).toLocalDate();
                    benchReturns.put(d, curr.subtract(prev).doubleValue() / prev.doubleValue());
                }
            }
            List<LocalDate> matched = portReturns.keySet().stream()
                    .filter(benchReturns::containsKey)
                    .sorted()
                    .toList();
            double[] pArr = new double[matched.size()];
            double[] bArr = new double[matched.size()];
            for (int i = 0; i < matched.size(); i++) {
                pArr[i] = portReturns.get(matched.get(i));
                bArr[i] = benchReturns.get(matched.get(i));
            }
            BetaStats bs = RiskAnalyticsCalculator.computeBetaAndCorrelation(pArr, bArr);
            MarketQuote q = quoteMap.get(inst.getId());
            items.add(new BenchmarkBetaItemDto(
                    inst.getSymbol(), inst.getDisplayName(), inst.getExchangeCode(),
                    bs.status(), bs.beta(), bs.correlation(), bs.matchedObservations(),
                    candles.isEmpty() ? "UNAVAILABLE" : candles.get(0).getSource(),
                    q != null ? q.getFreshness() : "SIMULATED",
                    bs.reason()
            ));
        }

        return new BetaResponseDto(
                period, "DAILY_SNAPSHOTS",
                "Beta and correlation use strictly date-matched daily returns against SIMULATED_HISTORICAL 1D benchmark candles.",
                items, Instant.now()
        );
    }

    @Transactional(readOnly = true)
    public ConcentrationDto getConcentration(UUID userId) {
        ValuedPortfolio vp = loadValuedPortfolio(userId);
        if (vp.totalValue.compareTo(BigDecimal.ZERO) <= 0) {
            return new ConcentrationDto("EMPTY", BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "UNKNOWN",
                    List.of(), List.of(), List.of(), List.of(), "Portfolio value is zero.", Instant.now());
        }

        List<ConcentrationBucketDto> byInst = vp.holdings.stream()
                .map(h -> new ConcentrationBucketDto(h.exchange + ":" + h.symbol, h.symbol + " (" + h.exchange + ")",
                        h.marketValue, pct(h.marketValue, vp.totalValue)))
                .sorted(Comparator.comparing(ConcentrationBucketDto::valueInr).reversed())
                .toList();

        List<ConcentrationBucketDto> bySector = aggregate(vp.holdings, h -> h.sector, vp.totalValue);
        List<ConcentrationBucketDto> byExchange = aggregate(vp.holdings, h -> h.exchange, vp.totalValue);
        List<ConcentrationBucketDto> byAssetClass = new ArrayList<>(aggregate(vp.holdings, h -> h.assetClass, vp.totalValue));
        if (vp.cashValue.compareTo(BigDecimal.ZERO) > 0) {
            byAssetClass.add(new ConcentrationBucketDto("CASH", "Cash (Available + Reserved)", vp.cashValue, pct(vp.cashValue, vp.totalValue)));
            byAssetClass.sort(Comparator.comparing(ConcentrationBucketDto::valueInr).reversed());
        }

        BigDecimal top5 = byInst.stream().limit(5).map(ConcentrationBucketDto::weightPct).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal top10 = byInst.stream().limit(10).map(ConcentrationBucketDto::weightPct).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal hhi = RiskAnalyticsCalculator.computeHhi(byAssetClass.stream().map(ConcentrationBucketDto::weightPct).toList());

        return new ConcentrationDto(
                "OK", vp.totalValue, vp.cashValue, pct(vp.cashValue, vp.totalValue),
                top5.setScale(2, RoundingMode.HALF_UP), top10.setScale(2, RoundingMode.HALF_UP),
                hhi, RiskAnalyticsCalculator.classifyHhi(hhi),
                byInst, bySector, byExchange, byAssetClass,
                "Cash is included in asset-class reconciliation and HHI. Unknown sectors are labeled UNCLASSIFIED.",
                Instant.now()
        );
    }

    @Transactional(readOnly = true)
    public ExposureDto getExposure(UUID userId) {
        ValuedPortfolio vp = loadValuedPortfolio(userId);
        if (vp.totalValue.compareTo(BigDecimal.ZERO) <= 0) {
            return new ExposureDto("EMPTY", BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                    List.of(), List.of(), List.of(), DISCLAIMER, Instant.now());
        }

        BigDecimal equityVal = vp.holdings.stream()
                .filter(h -> "EQUITY".equalsIgnoreCase(h.assetClass))
                .map(h -> h.marketValue).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(4, RoundingMode.HALF_UP);
        BigDecimal cryptoVal = vp.holdings.stream()
                .filter(h -> "CRYPTO".equalsIgnoreCase(h.assetClass))
                .map(h -> h.marketValue).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(4, RoundingMode.HALF_UP);
        BigDecimal unrealizedLoss = vp.holdings.stream()
                .map(h -> h.unrealizedPnl)
                .filter(p -> p.compareTo(BigDecimal.ZERO) < 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add).abs().setScale(4, RoundingMode.HALF_UP);

        List<ExposureWarningDto> warnings = new ArrayList<>();
        for (ValuedHolding h : vp.holdings) {
            BigDecimal w = pct(h.marketValue, vp.totalValue);
            if (w.compareTo(new BigDecimal("25")) > 0) {
                warnings.add(new ExposureWarningDto("SINGLE_POSITION_CONCENTRATION", "CAUTION",
                        "High Single-Position Weight (" + h.symbol + ": " + w + "%)",
                        "Single holding exceeds 25% of total portfolio equity. Diversification is an educational risk-management concept."));
            }
        }
        if (pct(equityVal, vp.totalValue).compareTo(new BigDecimal("85")) > 0) {
            warnings.add(new ExposureWarningDto("HIGH_EQUITY_EXPOSURE", "INFO",
                    "High Equity Allocation", "Equities represent over 85% of total portfolio value."));
        }
        if (vp.cashValue.compareTo(vp.totalValue) == 0) {
            warnings.add(new ExposureWarningDto("ALL_CASH", "INFO",
                    "100% Cash Allocation", "No open market positions are currently held."));
        }

        return new ExposureDto(
                "OK", vp.totalValue,
                equityVal, pct(equityVal, vp.totalValue),
                cryptoVal, pct(cryptoVal, vp.totalValue),
                vp.cashValue, pct(vp.cashValue, vp.totalValue),
                unrealizedLoss,
                aggregate(vp.holdings, h -> h.exchange, vp.totalValue),
                aggregate(vp.holdings, h -> h.sector, vp.totalValue),
                warnings, DISCLAIMER, Instant.now()
        );
    }

    private List<DatedEquity> loadEquitySeries(UUID userId, String period) {
        TradingAccount account = accountService.getAccountEntity(userId);
        List<DailySnapshot> all = snapshotRepository.findByAccountIdAndUserIdOrderBySnapshotDateAsc(account.getId(), userId);
        if (all.isEmpty()) return List.of();
        LocalDate end = all.get(all.size() - 1).getSnapshotDate();
        LocalDate start = switch (period) {
            case "1M" -> end.minusMonths(1);
            case "3M" -> end.minusMonths(3);
            case "6M" -> end.minusMonths(6);
            case "1Y" -> end.minusYears(1);
            default -> all.get(0).getSnapshotDate();
        };
        return all.stream()
                .filter(s -> !s.getSnapshotDate().isBefore(start))
                .map(s -> new DatedEquity(s.getSnapshotDate(), s.getTotalEquity(), s.getNetCashflowInr()))
                .toList();
    }

    private ValuedPortfolio loadValuedPortfolio(UUID userId) {
        TradingAccount account = accountService.getAccountEntity(userId);
        List<Holding> holdings = holdingRepository.findByUserIdAndAccountIdOrderBySymbolAsc(userId, account.getId());
        Map<UUID, Instrument> instMap = instrumentRepository.findAll().stream()
                .collect(Collectors.toMap(Instrument::getId, Function.identity(), (a, b) -> a));
        Map<UUID, MarketQuote> quoteMap = quoteRepository.findAll().stream()
                .collect(Collectors.toMap(MarketQuote::getInstrumentId, Function.identity(), (a, b) -> a));

        BigDecimal holdingsTotal = BigDecimal.ZERO;
        List<ValuedHolding> valued = new ArrayList<>();
        for (Holding h : holdings) {
            if (h.getQuantity().compareTo(BigDecimal.ZERO) <= 0) continue;
            Instrument inst = instMap.get(h.getInstrumentId());
            MarketQuote q = quoteMap.get(h.getInstrumentId());
            BigDecimal price = (q != null && q.getLastPrice() != null) ? q.getLastPrice() : h.getAvgBuyPrice();
            BigDecimal fx = fxService.getRateToInr(h.getCurrency());
            BigDecimal mv = price.multiply(h.getQuantity()).multiply(fx).setScale(4, RoundingMode.HALF_UP);
            BigDecimal unreal = mv.subtract(h.getInvestedAmountInr()).setScale(4, RoundingMode.HALF_UP);
            holdingsTotal = holdingsTotal.add(mv);
            valued.add(new ValuedHolding(
                    h.getSymbol(), h.getExchangeCode(),
                    inst != null && inst.getSector() != null && !inst.getSector().isBlank() ? inst.getSector() : "UNCLASSIFIED",
                    inst != null && inst.getAssetClassCode() != null ? inst.getAssetClassCode() : "UNCLASSIFIED",
                    mv, unreal
            ));
        }
        BigDecimal cash = account.getAvailableBalance().add(account.getReservedBalance()).setScale(4, RoundingMode.HALF_UP);
        return new ValuedPortfolio(cash.add(holdingsTotal).setScale(4, RoundingMode.HALF_UP), cash, valued);
    }

    private List<ConcentrationBucketDto> aggregate(List<ValuedHolding> items, Function<ValuedHolding, String> keyFn, BigDecimal total) {
        Map<String, BigDecimal> map = new HashMap<>();
        for (ValuedHolding h : items) {
            map.merge(keyFn.apply(h), h.marketValue, BigDecimal::add);
        }
        return map.entrySet().stream()
                .map(e -> new ConcentrationBucketDto(e.getKey(), e.getKey(), e.getValue().setScale(4, RoundingMode.HALF_UP), pct(e.getValue(), total)))
                .sorted(Comparator.comparing(ConcentrationBucketDto::valueInr).reversed())
                .toList();
    }

    private BigDecimal pct(BigDecimal num, BigDecimal den) {
        if (den == null || den.compareTo(BigDecimal.ZERO) <= 0) return BigDecimal.ZERO;
        return num.multiply(ONE_HUNDRED).divide(den, 2, RoundingMode.HALF_UP);
    }

    private String normalizePeriod(String raw) {
        if (raw == null || raw.isBlank()) return "3M";
        String p = raw.trim().toUpperCase();
        if (!ALLOWED_PERIODS.contains(p)) {
            throw new TradeXException("Invalid risk period: " + raw + ". Allowed: 1M, 3M, 6M, 1Y, ALL.",
                    HttpStatus.BAD_REQUEST, "INVALID_PERIOD");
        }
        return p;
    }

    private record ValuedHolding(String symbol, String exchange, String sector, String assetClass,
                                 BigDecimal marketValue, BigDecimal unrealizedPnl) {}

    private record ValuedPortfolio(BigDecimal totalValue, BigDecimal cashValue, List<ValuedHolding> holdings) {}
}
