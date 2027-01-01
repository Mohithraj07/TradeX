package com.tradex.market.service;

import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;

/**
 * Authoritative exchange holiday calendar helper for TradeX market session enforcement.
 *
 * - NYSE & Nasdaq: Official US equity market full-day holidays (2026 & 2027) published by NYSE / Nasdaq.
 *   References:
 *     https://www.nyse.com/markets/hours-calendars
 *     https://www.nasdaq.com/market-activity/stock-market-holiday-schedule
 * - NSE & BSE: Authoritative annual holiday circulars are published by NSE/BSE prior to each calendar year.
 *   No fabricated NSE/BSE holiday dates are hardcoded here; only weekend closure is enforced unless
 *   official circular dates are loaded.
 *   Reference: https://www.nseindia.com/resources/exchange-communication-holidays
 */
@Component
public class MarketHolidayCalendar {

    private static final Map<Integer, Set<LocalDate>> US_OFFICIAL_HOLIDAYS = Map.of(
            2026, Set.of(
                    LocalDate.of(2026, 1, 1),   // New Year's Day
                    LocalDate.of(2026, 1, 19),  // MLK Jr. Day
                    LocalDate.of(2026, 2, 16),  // Washington's Birthday
                    LocalDate.of(2026, 4, 3),   // Good Friday
                    LocalDate.of(2026, 5, 25),  // Memorial Day
                    LocalDate.of(2026, 6, 19),  // Juneteenth
                    LocalDate.of(2026, 7, 3),   // Independence Day (observed)
                    LocalDate.of(2026, 9, 7),   // Labor Day
                    LocalDate.of(2026, 11, 26), // Thanksgiving Day
                    LocalDate.of(2026, 12, 25)  // Christmas Day
            ),
            2027, Set.of(
                    LocalDate.of(2027, 1, 1),   // New Year's Day
                    LocalDate.of(2027, 1, 18),  // MLK Jr. Day
                    LocalDate.of(2027, 2, 15),  // Washington's Birthday
                    LocalDate.of(2027, 3, 26),  // Good Friday
                    LocalDate.of(2027, 5, 31),  // Memorial Day
                    LocalDate.of(2027, 6, 18),  // Juneteenth (observed)
                    LocalDate.of(2027, 7, 5),   // Independence Day (observed)
                    LocalDate.of(2027, 9, 6),   // Labor Day
                    LocalDate.of(2027, 11, 25), // Thanksgiving Day
                    LocalDate.of(2027, 12, 24)  // Christmas Day (observed)
            )
    );

    public boolean isOfficialHoliday(String exchangeCode, LocalDate date) {
        if (exchangeCode == null || date == null) return false;
        String code = exchangeCode.toUpperCase();
        if ("NYSE".equals(code) || "NASDAQ".equals(code)) {
            return US_OFFICIAL_HOLIDAYS.getOrDefault(date.getYear(), Set.of()).contains(date);
        }
        return false;
    }

    public boolean isTradingDay(String exchangeCode, LocalDate date) {
        if ("CRYPTO".equalsIgnoreCase(exchangeCode)) return true;
        DayOfWeek dow = date.getDayOfWeek();
        if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) return false;
        return !isOfficialHoliday(exchangeCode, date);
    }

    public LocalDate nextTradingDay(String exchangeCode, LocalDate from) {
        LocalDate candidate = from;
        while (!isTradingDay(exchangeCode, candidate)) {
            candidate = candidate.plusDays(1);
        }
        return candidate;
    }
}
