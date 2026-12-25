package com.tradex.chart.service;

import com.tradex.market.entity.OhlcvCandle;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class TechnicalIndicatorService {

    public Map<String, Object> computeIndicators(List<OhlcvCandle> candles) {
        List<Double> closes = candles.stream().map(c -> c.getClosePrice().doubleValue()).toList();
        List<Long> times = candles.stream().map(c -> c.getOpenTime().getEpochSecond()).toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("sma20", buildSeries(times, sma(closes, 20)));
        result.put("ema12", buildSeries(times, ema(closes, 12)));
        result.put("ema26", buildSeries(times, ema(closes, 26)));
        result.put("rsi14", buildSeries(times, rsi(closes, 14)));
        result.put("macd", computeMacd(times, closes));
        result.put("bollinger", computeBollinger(times, closes, 20, 2.0));
        return result;
    }

    private List<Map<String, Object>> buildSeries(List<Long> times, Double[] values) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (int i = 0; i < times.size(); i++) {
            if (values[i] != null && Double.isFinite(values[i])) {
                out.add(Map.of(
                        "time", times.get(i),
                        "value", BigDecimal.valueOf(values[i]).setScale(4, RoundingMode.HALF_UP)
                ));
            }
        }
        return out;
    }

    private Double[] sma(List<Double> data, int period) {
        Double[] out = new Double[data.size()];
        double sum = 0;
        for (int i = 0; i < data.size(); i++) {
            sum += data.get(i);
            if (i >= period) sum -= data.get(i - period);
            if (i >= period - 1) out[i] = sum / period;
        }
        return out;
    }

    private Double[] ema(List<Double> data, int period) {
        Double[] out = new Double[data.size()];
        if (data.size() < period) return out;
        double k = 2.0 / (period + 1);
        double sum = 0;
        for (int i = 0; i < period; i++) sum += data.get(i);
        out[period - 1] = sum / period;
        for (int i = period; i < data.size(); i++) {
            out[i] = data.get(i) * k + out[i - 1] * (1 - k);
        }
        return out;
    }

    private Double[] rsi(List<Double> data, int period) {
        Double[] out = new Double[data.size()];
        if (data.size() <= period) return out;
        double gainSum = 0, lossSum = 0;
        for (int i = 1; i <= period; i++) {
            double diff = data.get(i) - data.get(i - 1);
            if (diff >= 0) gainSum += diff;
            else lossSum -= diff;
        }
        double avgGain = gainSum / period;
        double avgLoss = lossSum / period;
        out[period] = avgLoss == 0 ? 100.0 : 100.0 - (100.0 / (1.0 + avgGain / avgLoss));
        for (int i = period + 1; i < data.size(); i++) {
            double diff = data.get(i) - data.get(i - 1);
            double gain = Math.max(diff, 0);
            double loss = Math.max(-diff, 0);
            avgGain = ((avgGain * (period - 1)) + gain) / period;
            avgLoss = ((avgLoss * (period - 1)) + loss) / period;
            out[i] = avgLoss == 0 ? 100.0 : 100.0 - (100.0 / (1.0 + avgGain / avgLoss));
        }
        return out;
    }

    private Map<String, Object> computeMacd(List<Long> times, List<Double> closes) {
        Double[] ema12 = ema(closes, 12);
        Double[] ema26 = ema(closes, 26);
        List<Double> macdLine = new ArrayList<>();
        List<Long> macdTimes = new ArrayList<>();
        for (int i = 0; i < closes.size(); i++) {
            if (ema12[i] != null && ema26[i] != null) {
                macdLine.add(ema12[i] - ema26[i]);
                macdTimes.add(times.get(i));
            }
        }
        Double[] signal = ema(macdLine, 9);
        return Map.of(
                "macd", buildSeries(macdTimes, macdLine.toArray(Double[]::new)),
                "signal", buildSeries(macdTimes, signal)
        );
    }

    private Map<String, Object> computeBollinger(List<Long> times, List<Double> closes, int period, double mult) {
        Double[] middle = sma(closes, period);
        Double[] upper = new Double[closes.size()];
        Double[] lower = new Double[closes.size()];
        for (int i = period - 1; i < closes.size(); i++) {
            double mean = middle[i];
            double sq = 0;
            for (int j = i - period + 1; j <= i; j++) {
                double d = closes.get(j) - mean;
                sq += d * d;
            }
            double std = Math.sqrt(sq / period);
            upper[i] = mean + mult * std;
            lower[i] = mean - mult * std;
        }
        return Map.of(
                "middle", buildSeries(times, middle),
                "upper", buildSeries(times, upper),
                "lower", buildSeries(times, lower)
        );
    }
}
