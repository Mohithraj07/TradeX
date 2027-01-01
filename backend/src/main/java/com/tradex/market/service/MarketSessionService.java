package com.tradex.market.service;

import org.springframework.stereotype.Service;

import java.time.*;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class MarketSessionService {

    private final MarketHolidayCalendar holidayCalendar;

    public MarketSessionService(MarketHolidayCalendar holidayCalendar) {
        this.holidayCalendar = holidayCalendar;
    }

    public MarketSessionService() {
        this(new MarketHolidayCalendar());
    }

    public record MarketSessionStatus(
            String exchangeCode,
            String timezone,
            String localTime,
            String status, // OPEN, PRE_MARKET, AFTER_HOURS, CLOSED
            boolean is24x7,
            boolean tradingAllowed
    ) {}

    public MarketSessionStatus getStatus(String exchangeCode) {
        String code = exchangeCode.toUpperCase();
        return switch (code) {
            case "CRYPTO" -> new MarketSessionStatus(
                    "CRYPTO", "UTC", Instant.now().toString(), "OPEN", true, true);
            case "NSE", "BSE" -> evaluateEquitySession(code, ZoneId.of("Asia/Kolkata"),
                    LocalTime.of(9, 15), LocalTime.of(15, 30), LocalTime.of(9, 0), LocalTime.of(16, 0));
            case "NASDAQ", "NYSE" -> evaluateEquitySession(code, ZoneId.of("America/New_York"),
                    LocalTime.of(9, 30), LocalTime.of(16, 0), LocalTime.of(4, 0), LocalTime.of(20, 0));
            default -> new MarketSessionStatus(code, "UTC", Instant.now().toString(), "CLOSED", false, false);
        };
    }

    public Map<String, MarketSessionStatus> getAllStatuses() {
        Map<String, MarketSessionStatus> map = new LinkedHashMap<>();
        for (String ex : new String[]{"NSE", "BSE", "NASDAQ", "NYSE", "CRYPTO"}) {
            map.put(ex, getStatus(ex));
        }
        return map;
    }

    private MarketSessionStatus evaluateEquitySession(
            String code, ZoneId zone,
            LocalTime regularOpen, LocalTime regularClose,
            LocalTime preOpen, LocalTime afterClose) {
        ZonedDateTime now = ZonedDateTime.now(zone);
        LocalDate today = now.toLocalDate();
        LocalTime lt = now.toLocalTime();

        String status;
        if (!holidayCalendar.isTradingDay(code, today)) {
            status = "CLOSED";
        } else if (!lt.isBefore(regularOpen) && lt.isBefore(regularClose)) {
            status = "OPEN";
        } else if (!lt.isBefore(preOpen) && lt.isBefore(regularOpen)) {
            status = "PRE_MARKET";
        } else if (!lt.isBefore(regularClose) && lt.isBefore(afterClose)) {
            status = "AFTER_HOURS";
        } else {
            status = "CLOSED";
        }
        return new MarketSessionStatus(code, zone.getId(), now.toLocalTime().withNano(0).toString(), status, false, "OPEN".equals(status));
    }
}
