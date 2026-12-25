package com.tradex.portfolio.service;

import com.tradex.account.entity.TradingAccount;
import com.tradex.account.service.AccountService;
import com.tradex.currency.service.CurrencyConversionService;
import com.tradex.market.entity.MarketQuote;
import com.tradex.market.repository.MarketQuoteRepository;
import com.tradex.portfolio.entity.Holding;
import com.tradex.portfolio.repository.HoldingRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class PortfolioService {

    private final HoldingRepository holdingRepository;
    private final MarketQuoteRepository quoteRepository;
    private final AccountService accountService;
    private final CurrencyConversionService fxService;

    public PortfolioService(
            HoldingRepository holdingRepository,
            MarketQuoteRepository quoteRepository,
            AccountService accountService,
            CurrencyConversionService fxService) {
        this.holdingRepository = holdingRepository;
        this.quoteRepository = quoteRepository;
        this.accountService = accountService;
        this.fxService = fxService;
    }

    public Map<String, Object> getPortfolioSummary(UUID userId) {
        TradingAccount account = accountService.getAccountEntity(userId);
        List<Map<String, Object>> holdingsView = getHoldingsView(userId);

        BigDecimal investedInr = BigDecimal.ZERO;
        BigDecimal currentValueInr = BigDecimal.ZERO;
        BigDecimal unrealizedPnlInr = BigDecimal.ZERO;

        for (Map<String, Object> h : holdingsView) {
            investedInr = investedInr.add((BigDecimal) h.get("investedAmountInr"));
            currentValueInr = currentValueInr.add((BigDecimal) h.get("currentValueInr"));
            unrealizedPnlInr = unrealizedPnlInr.add((BigDecimal) h.get("unrealizedPnlInr"));
        }

        BigDecimal totalEquity = account.getAvailableBalance()
                .add(account.getReservedBalance())
                .add(currentValueInr)
                .setScale(4, RoundingMode.HALF_UP);
        BigDecimal totalPnl = account.getRealizedPnl().add(unrealizedPnlInr).setScale(4, RoundingMode.HALF_UP);
        BigDecimal returnPct = account.getInitialCapital().compareTo(BigDecimal.ZERO) > 0
                ? totalEquity.subtract(account.getInitialCapital())
                    .multiply(new BigDecimal("100"))
                    .divide(account.getInitialCapital(), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("accountNumber", account.getAccountNumber());
        summary.put("accountType", account.getAccountType());
        summary.put("baseCurrency", account.getBaseCurrency());
        summary.put("initialCapital", account.getInitialCapital());
        summary.put("availableCash", account.getAvailableBalance());
        summary.put("reservedCash", account.getReservedBalance());
        summary.put("investedValueInr", investedInr.setScale(4, RoundingMode.HALF_UP));
        summary.put("currentHoldingsValueInr", currentValueInr.setScale(4, RoundingMode.HALF_UP));
        summary.put("totalEquityInr", totalEquity);
        summary.put("realizedPnlInr", account.getRealizedPnl());
        summary.put("unrealizedPnlInr", unrealizedPnlInr.setScale(4, RoundingMode.HALF_UP));
        summary.put("totalPnlInr", totalPnl);
        summary.put("overallReturnPct", returnPct);
        summary.put("holdingsCount", holdingsView.size());
        return summary;
    }

    public List<Map<String, Object>> getHoldingsView(UUID userId) {
        TradingAccount account = accountService.getAccountEntity(userId);
        List<Holding> holdings = holdingRepository.findByUserIdAndAccountIdOrderBySymbolAsc(userId, account.getId());
        List<Map<String, Object>> result = new ArrayList<>();

        for (Holding h : holdings) {
            if (h.getQuantity().compareTo(BigDecimal.ZERO) <= 0) continue;
            MarketQuote q = quoteRepository.findByInstrumentId(h.getInstrumentId()).orElse(null);
            BigDecimal ltp = q != null ? q.getLastPrice() : h.getAvgBuyPrice();
            BigDecimal fxRate = fxService.getRateToInr(h.getCurrency());
            BigDecimal currentValNative = ltp.multiply(h.getQuantity()).setScale(4, RoundingMode.HALF_UP);
            BigDecimal currentValInr = currentValNative.multiply(fxRate).setScale(4, RoundingMode.HALF_UP);
            BigDecimal unrealizedInr = currentValInr.subtract(h.getInvestedAmountInr()).setScale(4, RoundingMode.HALF_UP);
            BigDecimal pnlPct = h.getInvestedAmountInr().compareTo(BigDecimal.ZERO) > 0
                    ? unrealizedInr.multiply(new BigDecimal("100")).divide(h.getInvestedAmountInr(), 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", h.getId());
            m.put("symbol", h.getSymbol());
            m.put("exchangeCode", h.getExchangeCode());
            m.put("currency", h.getCurrency());
            m.put("quantity", h.getQuantity());
            m.put("reservedQuantity", h.getReservedQuantity());
            m.put("avgBuyPrice", h.getAvgBuyPrice());
            m.put("avgBuyFxRate", h.getAvgBuyFxRate());
            m.put("lastPrice", ltp);
            m.put("currentFxRate", fxRate);
            m.put("investedAmount", h.getInvestedAmount());
            m.put("investedAmountInr", h.getInvestedAmountInr());
            m.put("currentValueInr", currentValInr);
            m.put("unrealizedPnlInr", unrealizedInr);
            m.put("realizedPnlInr", h.getRealizedPnlInr());
            m.put("returnPct", pnlPct);
            m.put("freshness", q != null ? q.getFreshness() : "UNAVAILABLE");
            result.add(m);
        }
        return result;
    }
}
