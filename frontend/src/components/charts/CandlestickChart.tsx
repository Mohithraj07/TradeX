import React, { useEffect, useRef } from 'react';
import { createChart, CandlestickSeries, LineSeries, ColorType, type IChartApi } from 'lightweight-charts';
import type { CandlePoint } from '../../types';

interface IndicatorPoint {
  time: number;
  value: number;
}

interface CandlestickChartProps {
  candles: CandlePoint[];
  sma20?: IndicatorPoint[];
  ema12?: IndicatorPoint[];
  showSma?: boolean;
  showEma?: boolean;
  height?: number;
}

export const CandlestickChart: React.FC<CandlestickChartProps> = ({
  candles,
  sma20 = [],
  ema12 = [],
  showSma = false,
  showEma = false,
  height = 420,
}) => {
  const containerRef = useRef<HTMLDivElement>(null);
  const chartRef = useRef<IChartApi | null>(null);

  useEffect(() => {
    if (!containerRef.current) return;
    const chart = createChart(containerRef.current, {
      height,
      layout: {
        background: { type: ColorType.Solid, color: '#020617' },
        textColor: '#94a3b8',
      },
      grid: {
        vertLines: { color: '#1e293b' },
        horzLines: { color: '#1e293b' },
      },
      rightPriceScale: {
        borderColor: '#334155',
      },
      timeScale: {
        borderColor: '#334155',
        timeVisible: true,
      },
    });
    chartRef.current = chart;

    const candleSeries = chart.addSeries(CandlestickSeries, {
      upColor: '#10b981',
      downColor: '#f43f5e',
      borderVisible: false,
      wickUpColor: '#10b981',
      wickDownColor: '#f43f5e',
    });

    if (candles.length > 0) {
      candleSeries.setData(
        candles.map((c) => ({
          time: c.time as never,
          open: Number(c.open),
          high: Number(c.high),
          low: Number(c.low),
          close: Number(c.close),
        }))
      );
    }

    if (showSma && sma20.length > 0) {
      const s = chart.addSeries(LineSeries, { color: '#38bdf8', lineWidth: 2 });
      s.setData(sma20.map((p) => ({ time: p.time as never, value: Number(p.value) })));
    }
    if (showEma && ema12.length > 0) {
      const e = chart.addSeries(LineSeries, { color: '#f59e0b', lineWidth: 2 });
      e.setData(ema12.map((p) => ({ time: p.time as never, value: Number(p.value) })));
    }

    chart.timeScale().fitContent();

    const handleResize = () => {
      if (containerRef.current) {
        chart.applyOptions({ width: containerRef.current.clientWidth });
      }
    };
    window.addEventListener('resize', handleResize);
    return () => {
      window.removeEventListener('resize', handleResize);
      chart.remove();
    };
  }, [candles, sma20, ema12, showSma, showEma, height]);

  return <div ref={containerRef} className="w-full rounded overflow-hidden" />;
};
