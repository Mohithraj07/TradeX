package com.tradex.news.controller;

import com.tradex.common.response.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class ResearchController {

    @GetMapping("/news")
    public ApiResponse<Map<String, Object>> news() {
        return ApiResponse.ok(Map.of(
                "source", "LOCAL_EDUCATIONAL_FEED",
                "notice", "Live RSS/GDELT ingestion is configurable without paid API keys. No copyrighted articles are copied.",
                "items", List.of(
                        Map.of(
                                "id", "n1",
                                "headline", "Understanding Market Sessions: NSE/BSE vs NASDAQ/NYSE vs 24/7 Crypto",
                                "publisher", "TradeX Learning Desk",
                                "category", "EDUCATION",
                                "symbols", "NIFTY50,SPX,BTC",
                                "publishedAt", Instant.now().toString(),
                                "articleUrl", "/learning"
                        ),
                        Map.of(
                                "id", "n2",
                                "headline", "How Simulated Brokerage, STT, Stamp Duty, and GST Impact Equity Returns",
                                "publisher", "TradeX Learning Desk",
                                "category", "INDIA",
                                "symbols", "RELIANCE,TCS,HDFCBANK",
                                "publishedAt", Instant.now().minusSeconds(3600).toString(),
                                "articleUrl", "/risk-calculator"
                        ),
                        Map.of(
                                "id", "n3",
                                "headline", "Why Currency Risk Matters When Investing in US Tech Stocks from India",
                                "publisher", "TradeX Learning Desk",
                                "category", "GLOBAL",
                                "symbols", "AAPL,MSFT,NVDA",
                                "publishedAt", Instant.now().minusSeconds(7200).toString(),
                                "articleUrl", "/holdings"
                        )
                )
        ));
    }

    @GetMapping("/calendar")
    public ApiResponse<Map<String, Object>> calendar() {
        return ApiResponse.ok(Map.of(
                "notice", "Only verified public schedule dates are shown. Unverified actual/forecast values are marked UNAVAILABLE.",
                "events", List.of(
                        Map.of(
                                "eventName", "RBI Monetary Policy Committee Meeting (Scheduled Review)",
                                "country", "India",
                                "category", "CENTRAL_BANK",
                                "importance", "HIGH",
                                "actualValue", "UNAVAILABLE",
                                "forecastValue", "UNAVAILABLE",
                                "previousValue", "UNAVAILABLE",
                                "source", "RBI Public Calendar"
                        ),
                        Map.of(
                                "eventName", "US Federal Reserve FOMC Rate Decision",
                                "country", "United States",
                                "category", "CENTRAL_BANK",
                                "importance", "HIGH",
                                "actualValue", "UNAVAILABLE",
                                "forecastValue", "UNAVAILABLE",
                                "previousValue", "UNAVAILABLE",
                                "source", "Federal Reserve Public Schedule"
                        ),
                        Map.of(
                                "eventName", "India CPI Inflation Release",
                                "country", "India",
                                "category", "INFLATION",
                                "importance", "HIGH",
                                "actualValue", "UNAVAILABLE",
                                "forecastValue", "UNAVAILABLE",
                                "previousValue", "UNAVAILABLE",
                                "source", "MoSPI Public Schedule"
                        )
                )
        ));
    }
}
