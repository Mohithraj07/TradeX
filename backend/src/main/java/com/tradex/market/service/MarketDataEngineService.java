package com.tradex.market.service;

import com.tradex.instrument.entity.Instrument;
import com.tradex.instrument.repository.InstrumentRepository;
import com.tradex.market.entity.MarketQuote;
import com.tradex.market.entity.OhlcvCandle;
import com.tradex.market.provider.CoinbaseCryptoProvider;
import com.tradex.market.repository.MarketQuoteRepository;
import com.tradex.market.repository.OhlcvCandleRepository;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class MarketDataEngineService {

    private static final Logger log = LoggerFactory.getLogger(MarketDataEngineService.class);

    private final InstrumentRepository instrumentRepository;
    private final MarketQuoteRepository quoteRepository;
    private final OhlcvCandleRepository candleRepository;
    private final CoinbaseCryptoProvider coinbaseProvider;
    private final MarketDataProviderRegistry providerRegistry;
    private final ProviderHealthService providerHealthService;
    private final SimpMessagingTemplate messagingTemplate;
    private final boolean simulationEnabled;
    private final SecureRandom random = new SecureRandom();

    public MarketDataEngineService(
            InstrumentRepository instrumentRepository,
            MarketQuoteRepository quoteRepository,
            OhlcvCandleRepository candleRepository,
            CoinbaseCryptoProvider coinbaseProvider,
            MarketDataProviderRegistry providerRegistry,
            ProviderHealthService providerHealthService,
            SimpMessagingTemplate messagingTemplate,
            @Value("${tradex.providers.simulation.enabled:true}") boolean simulationEnabled) {
        this.instrumentRepository = instrumentRepository;
        this.quoteRepository = quoteRepository;
        this.candleRepository = candleRepository;
        this.coinbaseProvider = coinbaseProvider;
        this.providerRegistry = providerRegistry;
        this.providerHealthService = providerHealthService;
        this.messagingTemplate = messagingTemplate;
        this.simulationEnabled = simulationEnabled;
    }

    @PostConstruct
    @Transactional
    public void bootstrapInstrumentsAndQuotes() {
        try {
            if (instrumentRepository.count() == 0) {
                seedInstruments();
            }
            List<Instrument> all = instrumentRepository.findAll();
            for (Instrument inst : all) {
                if (quoteRepository.findByInstrumentId(inst.getId()).isEmpty()) {
                    quoteRepository.save(createInitialQuote(inst));
                }
                if (!candleRepository.existsByInstrumentIdAndTimeframe(inst.getId(), "1D")) {
                    seedHistoricalCandles(inst, "1D", 120);
                }
            }
            log.info("TradeX Market Data Engine bootstrapped with {} instruments", all.size());
        } catch (Exception e) {
            log.warn("Market data bootstrap skipped/deferred: {}", e.getMessage());
        }
    }

    private void seedInstruments() {
        List<SeedSpec> specs = List.of(
                // Indices
                new SeedSpec("NIFTY50", "NIFTY 50 Index", "NSE", "INDEX", "INR", "Index", "Benchmark", "24150.00", true, false, 2, "1"),
                new SeedSpec("BANKNIFTY", "NIFTY Bank Index", "NSE", "INDEX", "INR", "Index", "Banking", "51840.00", true, false, 2, "1"),
                new SeedSpec("SENSEX", "BSE SENSEX Index", "BSE", "INDEX", "INR", "Index", "Benchmark", "79620.00", true, false, 2, "1"),
                new SeedSpec("SPX", "S&P 500 Index", "NYSE", "INDEX", "USD", "Index", "Benchmark", "5980.00", true, false, 2, "1"),
                new SeedSpec("IXIC", "NASDAQ Composite", "NASDAQ", "INDEX", "USD", "Index", "Technology", "19450.00", true, false, 2, "1"),
                new SeedSpec("DJI", "Dow Jones Industrial Average", "NYSE", "INDEX", "USD", "Index", "Benchmark", "43250.00", true, false, 2, "1"),

                // NSE Blue Chips
                new SeedSpec("RELIANCE", "Reliance Industries Ltd", "NSE", "EQUITY", "INR", "Energy", "Oil & Gas / Telecom", "1285.50", false, true, 2, "1"),
                new SeedSpec("TCS", "Tata Consultancy Services Ltd", "NSE", "EQUITY", "INR", "Technology", "IT Services", "4120.75", false, true, 2, "1"),
                new SeedSpec("HDFCBANK", "HDFC Bank Ltd", "NSE", "EQUITY", "INR", "Banking", "Private Banking", "1745.20", false, true, 2, "1"),
                new SeedSpec("INFY", "Infosys Ltd", "NSE", "EQUITY", "INR", "Technology", "IT Services", "1892.40", false, true, 2, "1"),
                new SeedSpec("ICICIBANK", "ICICI Bank Ltd", "NSE", "EQUITY", "INR", "Banking", "Private Banking", "1298.80", false, true, 2, "1"),
                new SeedSpec("SBIN", "State Bank of India", "NSE", "EQUITY", "INR", "Banking", "Public Banking", "842.60", false, true, 2, "1"),
                new SeedSpec("ITC", "ITC Ltd", "NSE", "EQUITY", "INR", "FMCG", "Consumer Staples", "478.30", false, true, 2, "1"),
                new SeedSpec("BHARTIARTL", "Bharti Airtel Ltd", "NSE", "EQUITY", "INR", "Telecom", "Telecommunications", "1615.90", false, true, 2, "1"),
                new SeedSpec("LT", "Larsen & Toubro Ltd", "NSE", "EQUITY", "INR", "Infrastructure", "Engineering", "3625.00", false, true, 2, "1"),
                new SeedSpec("TATAMOTORS", "Tata Motors Ltd", "NSE", "EQUITY", "INR", "Auto", "Automobiles", "795.40", false, true, 2, "1"),

                // BSE Listings (separate tradable instruments from NSE)
                new SeedSpec("RELIANCE", "Reliance Industries Ltd (BSE)", "BSE", "EQUITY", "INR", "Energy", "Oil & Gas / Telecom", "1285.80", false, true, 2, "1"),
                new SeedSpec("TCS", "Tata Consultancy Services (BSE)", "BSE", "EQUITY", "INR", "Technology", "IT Services", "4121.10", false, true, 2, "1"),
                new SeedSpec("HDFCBANK", "HDFC Bank Ltd (BSE)", "BSE", "EQUITY", "INR", "Banking", "Private Banking", "1745.45", false, true, 2, "1"),

                // US Stocks (NASDAQ / NYSE)
                new SeedSpec("AAPL", "Apple Inc.", "NASDAQ", "EQUITY", "USD", "Technology", "Consumer Electronics", "248.50", false, true, 2, "0.01"),
                new SeedSpec("MSFT", "Microsoft Corporation", "NASDAQ", "EQUITY", "USD", "Technology", "Software & Cloud", "442.80", false, true, 2, "0.01"),
                new SeedSpec("NVDA", "NVIDIA Corporation", "NASDAQ", "EQUITY", "USD", "Technology", "Semiconductors", "138.40", false, true, 2, "0.01"),
                new SeedSpec("GOOGL", "Alphabet Inc.", "NASDAQ", "EQUITY", "USD", "Technology", "Internet & AI", "192.60", false, true, 2, "0.01"),
                new SeedSpec("AMZN", "Amazon.com Inc.", "NASDAQ", "EQUITY", "USD", "Consumer", "E-Commerce & Cloud", "225.30", false, true, 2, "0.01"),
                new SeedSpec("TSLA", "Tesla Inc.", "NASDAQ", "EQUITY", "USD", "Auto", "EV & Energy", "418.20", false, true, 2, "0.01"),
                new SeedSpec("JPM", "JPMorgan Chase & Co.", "NYSE", "EQUITY", "USD", "Banking", "Investment Banking", "244.10", false, true, 2, "0.01"),
                new SeedSpec("JNJ", "Johnson & Johnson", "NYSE", "EQUITY", "USD", "Healthcare", "Pharmaceuticals", "146.75", false, true, 2, "0.01"),

                // Cryptocurrency (24/7 Spot)
                new SeedSpec("BTC", "Bitcoin", "CRYPTO", "CRYPTO", "USD", "Crypto", "Layer 1", "96450.00", false, true, 2, "0.0001"),
                new SeedSpec("ETH", "Ethereum", "CRYPTO", "CRYPTO", "USD", "Crypto", "Smart Contracts", "3420.00", false, true, 2, "0.001"),
                new SeedSpec("SOL", "Solana", "CRYPTO", "CRYPTO", "USD", "Crypto", "Layer 1", "198.50", false, true, 2, "0.01"),
                new SeedSpec("BNB", "BNB", "CRYPTO", "CRYPTO", "USD", "Crypto", "Exchange Token", "695.00", false, true, 2, "0.01"),
                new SeedSpec("XRP", "XRP", "CRYPTO", "CRYPTO", "USD", "Crypto", "Payments", "2.28", false, true, 4, "1")
        );

        for (SeedSpec s : specs) {
            Instrument i = new Instrument();
            i.setSymbol(s.symbol);
            i.setDisplayName(s.name);
            i.setExchangeCode(s.exchange);
            i.setAssetClassCode(s.assetClass);
            i.setCurrency(s.currency);
            i.setSector(s.sector);
            i.setIndustry(s.industry);
            i.setReferencePrice(new BigDecimal(s.price));
            i.setPreviousClose(new BigDecimal(s.price));
            i.setIndex(s.isIndex);
            i.setTradable(s.tradable);
            i.setDecimalPrecision(s.precision);
            i.setMinQuantity(new BigDecimal(s.minQty));
            i.setTickSize("CRYPTO".equals(s.exchange) ? new BigDecimal("0.01") : new BigDecimal("0.05"));
            i.setDataProvider("CRYPTO".equals(s.exchange) ? "COINBASE_PUBLIC_SPOT" : "SIMULATED");
            instrumentRepository.save(i);
        }
    }

    private MarketQuote createInitialQuote(Instrument inst) {
        BigDecimal p = inst.getReferencePrice();
        BigDecimal spread = p.multiply(new BigDecimal("0.0005")).setScale(6, RoundingMode.HALF_UP);
        MarketQuote q = new MarketQuote();
        q.setInstrumentId(inst.getId());
        q.setSymbol(inst.getSymbol());
        q.setExchangeCode(inst.getExchangeCode());
        q.setLastPrice(p);
        q.setPreviousClose(inst.getPreviousClose());
        q.setDayOpen(p);
        q.setDayHigh(p.multiply(new BigDecimal("1.008")).setScale(6, RoundingMode.HALF_UP));
        q.setDayLow(p.multiply(new BigDecimal("0.992")).setScale(6, RoundingMode.HALF_UP));
        q.setChangeAmount(BigDecimal.ZERO);
        q.setChangePercent(BigDecimal.ZERO);
        q.setVolume(BigDecimal.valueOf(100000L + random.nextInt(900000)));
        q.setBidPrice(p.subtract(spread));
        q.setAskPrice(p.add(spread));
        q.setBidQty(BigDecimal.valueOf(250 + random.nextInt(500)));
        q.setAskQty(BigDecimal.valueOf(250 + random.nextInt(500)));
        q.setFreshness("SIMULATED");
        q.setSource("SIMULATED_SEED");
        q.setQuoteTimestamp(Instant.now());
        return q;
    }

    public void seedHistoricalCandles(Instrument inst, String timeframe, int bars) {
        List<OhlcvCandle> list = new ArrayList<>(bars);
        BigDecimal price = inst.getReferencePrice().multiply(new BigDecimal("0.90")).setScale(6, RoundingMode.HALF_UP);
        Instant start = Instant.now().minus(bars, ChronoUnit.DAYS).truncatedTo(ChronoUnit.DAYS);

        for (int i = 0; i < bars; i++) {
            double pct = (random.nextDouble() - 0.48) * 0.032; // slight upward drift
            BigDecimal open = price;
            BigDecimal close = open.multiply(BigDecimal.valueOf(1.0 + pct)).max(new BigDecimal("0.01"))
                    .setScale(6, RoundingMode.HALF_UP);
            BigDecimal wickUp = BigDecimal.valueOf(1.0 + random.nextDouble() * 0.015);
            BigDecimal wickDn = BigDecimal.valueOf(1.0 - random.nextDouble() * 0.015);
            BigDecimal high = open.max(close).multiply(wickUp).setScale(6, RoundingMode.HALF_UP);
            BigDecimal low = open.min(close).multiply(wickDn).max(new BigDecimal("0.01"))
                    .setScale(6, RoundingMode.HALF_UP);

            OhlcvCandle c = new OhlcvCandle();
            c.setInstrumentId(inst.getId());
            c.setTimeframe(timeframe);
            c.setOpenTime(start.plus(i, ChronoUnit.DAYS));
            c.setOpenPrice(open);
            c.setHighPrice(high);
            c.setLowPrice(low);
            c.setClosePrice(close);
            c.setVolume(BigDecimal.valueOf(50000L + random.nextInt(500000)));
            c.setSource("SIMULATED_HISTORICAL");
            list.add(c);
            price = close;
        }
        candleRepository.saveAll(list);
    }

    @Scheduled(fixedDelayString = "${tradex.providers.simulation.tick-interval-ms:4000}")
    @Transactional
    public void tickSimulatedMarketData() {
        if (!simulationEnabled) return;
        List<MarketQuote> quotes = quoteRepository.findAll();
        if (quotes.isEmpty()) return;

        List<MarketQuote> updated = new ArrayList<>();
        for (MarketQuote q : quotes) {
            if ("LIVE".equals(q.getFreshness()) && "COINBASE_PUBLIC_SPOT".equals(q.getSource())) {
                continue;
            }
            double drift = (random.nextDouble() - 0.5) * 0.004; // +/- 0.2% per tick
            BigDecimal newPrice = q.getLastPrice()
                    .multiply(BigDecimal.valueOf(1.0 + drift))
                    .max(new BigDecimal("0.01"))
                    .setScale(6, RoundingMode.HALF_UP);
            applyQuotePrice(q, newPrice, "SIMULATED", "SIMULATED_ENGINE");
            updated.add(q);
        }
        if (!updated.isEmpty()) {
            quoteRepository.saveAll(updated);
            providerHealthService.recordSuccess("SIMULATED_ENGINE");
            try {
                messagingTemplate.convertAndSend("/topic/market/quotes", updated);
            } catch (Exception ignored) {
                // Broker might not have subscribers yet
            }
        }
    }

    @Scheduled(fixedDelayString = "${tradex.providers.crypto.poll-interval-ms:20000}")
    @Transactional
    public void pollLiveCryptoQuotes() {
        List<Instrument> cryptos = instrumentRepository.findByExchangeCodeIgnoreCaseOrderBySymbolAsc("CRYPTO");
        // P1-M-1 & P1-L-1: Track attempted/succeeded counts per actual resolved provider name
        Map<String, int[]> providerStats = new LinkedHashMap<>();
        for (Instrument c : cryptos) {
            var providerOpt = providerRegistry.resolveAvailableProvider(c.getExchangeCode(), c.getSymbol());
            if (providerOpt.isEmpty()) {
                continue;
            }
            var provider = providerOpt.get();
            String providerName = provider.getProviderName();
            int[] counts = providerStats.computeIfAbsent(providerName, k -> new int[2]);
            counts[0]++; // attempted
            Optional<BigDecimal> priceOpt;
            try {
                priceOpt = provider.fetchLatestPrice(c.getSymbol(), c.getCurrency());
            } catch (Exception ex) {
                log.warn("Provider {} threw exception for {}: {}", providerName, c.getSymbol(), ex.getMessage());
                priceOpt = Optional.empty();
            }
            if (priceOpt.isPresent()) {
                counts[1]++; // succeeded
                BigDecimal livePrice = priceOpt.get();
                quoteRepository.findByInstrumentId(c.getId()).ifPresent(q -> {
                    BigDecimal scaledLive = livePrice.setScale(6, RoundingMode.HALF_UP);
                    if (!providerName.equals(q.getSource())) {
                        q.setPreviousClose(scaledLive);
                        q.setDayOpen(scaledLive);
                        q.setDayHigh(scaledLive);
                        q.setDayLow(scaledLive);
                    }
                    applyQuotePrice(q, scaledLive, "LIVE", providerName);
                    quoteRepository.save(q);
                    try {
                        messagingTemplate.convertAndSend("/topic/market/quotes", List.of(q));
                    } catch (Exception ignored) {}
                });
            }
        }
        for (Map.Entry<String, int[]> entry : providerStats.entrySet()) {
            String providerName = entry.getKey();
            int attempted = entry.getValue()[0];
            int succeeded = entry.getValue()[1];
            if (attempted <= 0) continue;
            if (succeeded == attempted) {
                providerHealthService.recordSuccess(providerName);
            } else if (succeeded > 0) {
                providerHealthService.recordDegraded(providerName,
                        "Partial poll success: " + succeeded + "/" + attempted + " pairs");
            } else {
                providerHealthService.recordFailure(providerName,
                        "All " + attempted + " crypto spot polls failed");
            }
        }
    }

    private void applyQuotePrice(MarketQuote q, BigDecimal newPrice, String freshness, String source) {
        q.setLastPrice(newPrice);
        if (q.getDayHigh() == null || newPrice.compareTo(q.getDayHigh()) > 0) q.setDayHigh(newPrice);
        if (q.getDayLow() == null || newPrice.compareTo(q.getDayLow()) < 0) q.setDayLow(newPrice);
        BigDecimal prev = q.getPreviousClose();
        BigDecimal chg = newPrice.subtract(prev).setScale(6, RoundingMode.HALF_UP);
        q.setChangeAmount(chg);
        if (prev.compareTo(BigDecimal.ZERO) > 0) {
            q.setChangePercent(chg.multiply(new BigDecimal("100")).divide(prev, 4, RoundingMode.HALF_UP));
        }
        BigDecimal halfSpread = newPrice.multiply(new BigDecimal("0.0004")).setScale(6, RoundingMode.HALF_UP);
        q.setBidPrice(newPrice.subtract(halfSpread));
        q.setAskPrice(newPrice.add(halfSpread));
        q.setVolume(q.getVolume().add(BigDecimal.valueOf(random.nextInt(500) + 10)));
        q.setFreshness(freshness);
        q.setSource(source);
        q.setQuoteTimestamp(Instant.now());
    }

    private record SeedSpec(
            String symbol, String name, String exchange, String assetClass, String currency,
            String sector, String industry, String price, boolean isIndex, boolean tradable,
            int precision, String minQty
    ) {}
}
