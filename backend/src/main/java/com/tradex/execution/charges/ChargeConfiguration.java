package com.tradex.execution.charges;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "charge_configurations")
public class ChargeConfiguration {

    @Id
    private UUID id;

    @Column(name = "exchange_code", nullable = false, length = 16)
    private String exchangeCode;

    @Column(name = "trade_segment", nullable = false, length = 24)
    private String tradeSegment = "DELIVERY";

    @Column(name = "brokerage_pct", nullable = false, precision = 10, scale = 6)
    private BigDecimal brokeragePct = BigDecimal.ZERO;

    @Column(name = "brokerage_flat_max", nullable = false, precision = 12, scale = 4)
    private BigDecimal brokerageFlatMax = new BigDecimal("20.0000");

    @Column(name = "stt_buy_pct", nullable = false, precision = 10, scale = 6)
    private BigDecimal sttBuyPct = BigDecimal.ZERO;

    @Column(name = "stt_sell_pct", nullable = false, precision = 10, scale = 6)
    private BigDecimal sttSellPct = BigDecimal.ZERO;

    @Column(name = "exchange_txn_pct", nullable = false, precision = 10, scale = 6)
    private BigDecimal exchangeTxnPct = BigDecimal.ZERO;

    @Column(name = "gst_pct", nullable = false, precision = 10, scale = 6)
    private BigDecimal gstPct = new BigDecimal("0.180000");

    @Column(name = "sebi_fee_pct", nullable = false, precision = 10, scale = 6)
    private BigDecimal sebiFeePct = BigDecimal.ZERO;

    @Column(name = "stamp_duty_buy_pct", nullable = false, precision = 10, scale = 6)
    private BigDecimal stampDutyBuyPct = BigDecimal.ZERO;

    @Column(nullable = false, length = 10)
    private String currency = "INR";

    public UUID getId() { return id; }
    public String getExchangeCode() { return exchangeCode; }
    public String getTradeSegment() { return tradeSegment; }
    public BigDecimal getBrokeragePct() { return brokeragePct; }
    public BigDecimal getBrokerageFlatMax() { return brokerageFlatMax; }
    public BigDecimal getSttBuyPct() { return sttBuyPct; }
    public BigDecimal getSttSellPct() { return sttSellPct; }
    public BigDecimal getExchangeTxnPct() { return exchangeTxnPct; }
    public BigDecimal getGstPct() { return gstPct; }
    public BigDecimal getSebiFeePct() { return sebiFeePct; }
    public BigDecimal getStampDutyBuyPct() { return stampDutyBuyPct; }
    public String getCurrency() { return currency; }
}
