package com.tradex.alert.service;

import com.tradex.alert.entity.AlertEvent;
import com.tradex.alert.entity.Notification;
import com.tradex.alert.entity.PriceAlert;
import com.tradex.alert.repository.AlertEventRepository;
import com.tradex.alert.repository.NotificationRepository;
import com.tradex.alert.repository.PriceAlertRepository;
import com.tradex.common.exception.TradeXException;
import com.tradex.instrument.entity.Instrument;
import com.tradex.instrument.repository.InstrumentRepository;
import com.tradex.market.entity.MarketQuote;
import com.tradex.market.repository.MarketQuoteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AlertEngineService {

    private static final Logger log = LoggerFactory.getLogger(AlertEngineService.class);
    private static final Set<String> ALLOWED_TYPES = Set.of(
            "PRICE_ABOVE", "PRICE_BELOW", "PERCENT_CHANGE_ABOVE", "PERCENT_CHANGE_BELOW");
    private static final Set<String> ALLOWED_MODES = Set.of("ONCE", "REPEAT_ON_RESET");

    private final PriceAlertRepository alertRepository;
    private final AlertEventRepository eventRepository;
    private final NotificationRepository notificationRepository;
    private final InstrumentRepository instrumentRepository;
    private final MarketQuoteRepository quoteRepository;
    private final boolean evaluatorEnabled;

    public AlertEngineService(
            PriceAlertRepository alertRepository,
            AlertEventRepository eventRepository,
            NotificationRepository notificationRepository,
            InstrumentRepository instrumentRepository,
            MarketQuoteRepository quoteRepository,
            @Value("${tradex.alerts.evaluator-enabled:true}") boolean evaluatorEnabled) {
        this.alertRepository = alertRepository;
        this.eventRepository = eventRepository;
        this.notificationRepository = notificationRepository;
        this.instrumentRepository = instrumentRepository;
        this.quoteRepository = quoteRepository;
        this.evaluatorEnabled = evaluatorEnabled;
    }

    public record CreateAlertRequest(
            String symbol,
            String exchangeCode,
            String alertType,
            BigDecimal thresholdValue,
            String triggerMode,
            Instant expiresAt,
            String notes
    ) {}

    public record UpdateAlertRequest(
            BigDecimal thresholdValue,
            Boolean enabled,
            String triggerMode,
            Instant expiresAt,
            String notes
    ) {}

    @Transactional(readOnly = true)
    public List<PriceAlert> listAlerts(UUID userId) {
        return alertRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional(readOnly = true)
    public PriceAlert getAlert(UUID userId, UUID alertId) {
        return alertRepository.findByIdAndUserId(alertId, userId)
                .orElseThrow(() -> new TradeXException("Alert not found", HttpStatus.NOT_FOUND));
    }

    @Transactional
    public PriceAlert createAlert(UUID userId, CreateAlertRequest req) {
        if (req == null || req.symbol() == null || req.symbol().isBlank()) {
            throw new TradeXException("Symbol is required", HttpStatus.BAD_REQUEST);
        }
        String type = normalizeType(req.alertType());
        String mode = (req.triggerMode() == null || req.triggerMode().isBlank()) ? "ONCE" : req.triggerMode().trim().toUpperCase();
        if (!ALLOWED_MODES.contains(mode)) {
            throw new TradeXException("Invalid trigger mode: " + req.triggerMode(), HttpStatus.BAD_REQUEST);
        }
        if (req.thresholdValue() == null) {
            throw new TradeXException("Threshold value is required", HttpStatus.BAD_REQUEST);
        }
        if ((type.equals("PRICE_ABOVE") || type.equals("PRICE_BELOW")) && req.thresholdValue().compareTo(BigDecimal.ZERO) <= 0) {
            throw new TradeXException("Price threshold must be positive", HttpStatus.BAD_REQUEST);
        }
        String ex = (req.exchangeCode() == null || req.exchangeCode().isBlank()) ? "NSE" : req.exchangeCode().trim().toUpperCase();
        Instrument inst = instrumentRepository.findBySymbolIgnoreCaseAndExchangeCodeIgnoreCase(req.symbol().trim(), ex)
                .orElseThrow(() -> new TradeXException("Instrument not found: " + req.symbol() + " (" + ex + ")", HttpStatus.NOT_FOUND));

        PriceAlert alert = new PriceAlert();
        alert.setUserId(userId);
        alert.setInstrumentId(inst.getId());
        alert.setSymbol(inst.getSymbol());
        alert.setExchangeCode(inst.getExchangeCode());
        alert.setAlertType(type);
        alert.setThresholdValue(req.thresholdValue());
        alert.setTriggerMode(mode);
        alert.setEnabled(true);
        alert.setExpiresAt(req.expiresAt());
        alert.setNotes(req.notes() != null && req.notes().length() > 255 ? req.notes().substring(0, 255) : req.notes());
        return alertRepository.save(alert);
    }

    @Transactional
    public PriceAlert updateAlert(UUID userId, UUID alertId, UpdateAlertRequest req) {
        PriceAlert alert = getAlert(userId, alertId);
        if (req.thresholdValue() != null) {
            if ((alert.getAlertType().equals("PRICE_ABOVE") || alert.getAlertType().equals("PRICE_BELOW"))
                    && req.thresholdValue().compareTo(BigDecimal.ZERO) <= 0) {
                throw new TradeXException("Price threshold must be positive", HttpStatus.BAD_REQUEST);
            }
            alert.setThresholdValue(req.thresholdValue());
        }
        if (req.enabled() != null) {
            alert.setEnabled(req.enabled());
            if (req.enabled()) {
                alert.setTriggeredOnce(false);
            }
        }
        if (req.triggerMode() != null && !req.triggerMode().isBlank()) {
            String mode = req.triggerMode().trim().toUpperCase();
            if (!ALLOWED_MODES.contains(mode)) {
                throw new TradeXException("Invalid trigger mode: " + req.triggerMode(), HttpStatus.BAD_REQUEST);
            }
            alert.setTriggerMode(mode);
        }
        if (req.expiresAt() != null) alert.setExpiresAt(req.expiresAt());
        if (req.notes() != null) alert.setNotes(req.notes().length() > 255 ? req.notes().substring(0, 255) : req.notes());
        return alertRepository.save(alert);
    }

    @Transactional
    public void deleteAlert(UUID userId, UUID alertId) {
        PriceAlert alert = getAlert(userId, alertId);
        alertRepository.delete(alert);
    }

    @Transactional(readOnly = true)
    public Page<AlertEvent> getHistory(UUID userId, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        return eventRepository.findByUserIdOrderByTriggeredAtDesc(userId, PageRequest.of(safePage, safeSize));
    }

    @Scheduled(fixedDelayString = "${tradex.alerts.evaluation-interval-ms:15000}")
    public void scheduledEvaluate() {
        if (!evaluatorEnabled) return;
        try {
            evaluateEnabledAlerts();
        } catch (Exception ex) {
            log.warn("Alert evaluation cycle failed safely: {}", ex.getMessage());
        }
    }

    /**
     * Evaluates all enabled alerts using batch quote lookup and PostgreSQL-authoritative
     * deduplication. Safe to call repeatedly or concurrently.
     */
    @Transactional
    public int evaluateEnabledAlerts() {
        List<PriceAlert> alerts = alertRepository.findByEnabledTrue();
        if (alerts.isEmpty()) return 0;

        Map<UUID, MarketQuote> quoteMap = quoteRepository.findAll().stream()
                .collect(Collectors.toMap(MarketQuote::getInstrumentId, Function.identity(), (a, b) -> a));

        Instant now = Instant.now();
        int triggeredCount = 0;

        for (PriceAlert alert : alerts) {
            if (alert.getExpiresAt() != null && now.isAfter(alert.getExpiresAt())) {
                alert.setEnabled(false);
                alertRepository.save(alert);
                continue;
            }
            MarketQuote quote = quoteMap.get(alert.getInstrumentId());
            if (quote == null || quote.getLastPrice() == null) {
                continue; // Do not fabricate prices
            }

            BigDecimal observed = switch (alert.getAlertType()) {
                case "PRICE_ABOVE", "PRICE_BELOW" -> quote.getLastPrice();
                default -> quote.getChangePercent() != null ? quote.getChangePercent() : BigDecimal.ZERO;
            };

            boolean conditionMet = switch (alert.getAlertType()) {
                case "PRICE_ABOVE", "PERCENT_CHANGE_ABOVE" -> observed.compareTo(alert.getThresholdValue()) >= 0;
                case "PRICE_BELOW", "PERCENT_CHANGE_BELOW" -> observed.compareTo(alert.getThresholdValue()) <= 0;
                default -> false;
            };

            alert.setLastEvaluatedAt(now);
            alert.setLastObservedPrice(quote.getLastPrice());
            alert.setLastDataSource(quote.getSource());

            boolean shouldTrigger = false;
            if ("ONCE".equals(alert.getTriggerMode())) {
                shouldTrigger = conditionMet && !alert.isTriggeredOnce();
            } else {
                // REPEAT_ON_RESET: triggers only on false -> true transition
                shouldTrigger = conditionMet && !alert.isConditionMetLast();
            }

            if (shouldTrigger) {
                String dedupKey = alert.getId() + ":" + alert.getTriggerCount() + ":" + quote.getSource();
                if (!eventRepository.existsByAlertIdAndEventDedupKey(alert.getId(), dedupKey)) {
                    String msg = String.format("%s (%s) %s threshold %s — observed %s [%s/%s].",
                            alert.getSymbol(), alert.getExchangeCode(),
                            alert.getAlertType().replace('_', ' '),
                            alert.getThresholdValue().stripTrailingZeros().toPlainString(),
                            observed.stripTrailingZeros().toPlainString(),
                            quote.getSource(), quote.getFreshness());
                    try {
                        AlertEvent ev = new AlertEvent();
                        ev.setAlertId(alert.getId());
                        ev.setUserId(alert.getUserId());
                        ev.setSymbol(alert.getSymbol());
                        ev.setExchangeCode(alert.getExchangeCode());
                        ev.setAlertType(alert.getAlertType());
                        ev.setThresholdValue(alert.getThresholdValue());
                        ev.setObservedValue(observed);
                        ev.setDataSource(quote.getSource());
                        ev.setDataFreshness(quote.getFreshness());
                        ev.setEventDedupKey(dedupKey);
                        ev.setMessage(msg);
                        eventRepository.save(ev);

                        String notifKey = "alert_ev:" + dedupKey;
                        if (!notificationRepository.existsByDedupKey(notifKey)) {
                            Notification n = new Notification();
                            n.setUserId(alert.getUserId());
                            n.setCategory("PRICE_ALERT");
                            n.setTitle("Alert: " + alert.getSymbol() + " (" + alert.getExchangeCode() + ")");
                            n.setMessage(msg);
                            n.setSymbol(alert.getSymbol());
                            n.setExchangeCode(alert.getExchangeCode());
                            n.setAlertId(alert.getId());
                            n.setDedupKey(notifKey);
                            notificationRepository.save(n);
                        }

                        alert.setTriggerCount(alert.getTriggerCount() + 1);
                        alert.setLastTriggeredAt(now);
                        if ("ONCE".equals(alert.getTriggerMode())) {
                            alert.setTriggeredOnce(true);
                            alert.setEnabled(false);
                        }
                        triggeredCount++;
                    } catch (DataIntegrityViolationException dup) {
                        log.debug("Deduplicated concurrent alert event for alert={}", alert.getId());
                    }
                }
            }

            alert.setConditionMetLast(conditionMet);
            alertRepository.save(alert);
        }
        return triggeredCount;
    }

    private String normalizeType(String raw) {
        if (raw == null || raw.isBlank()) throw new TradeXException("Alert type is required", HttpStatus.BAD_REQUEST);
        String t = raw.trim().toUpperCase();
        if (!ALLOWED_TYPES.contains(t)) {
            throw new TradeXException("Invalid alert type: " + raw, HttpStatus.BAD_REQUEST);
        }
        return t;
    }
}
