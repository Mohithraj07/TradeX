import React, { useEffect, useRef } from 'react';
import { createChart, AreaSeries, type Time } from 'lightweight-charts';
import type { PortfolioSnapshotPoint } from '../../types';

interface Props {
  points: PortfolioSnapshotPoint[];
  height?: number;
}

export const PortfolioHistoryChart: React.FC<Props> = ({ points, height = 260 }) => {
  const containerRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    const el = containerRef.current;
    if (!el || points.length < 2) return;

    const chart = createChart(el, {
      height,
      layout: {
        background: { color: 'transparent' },
        textColor: '#94a3b8',
      },
      grid: {
        vertLines: { color: 'rgba(148, 163, 184, 0.08)' },
        horzLines: { color: 'rgba(148, 163, 184, 0.08)' },
      },
      rightPriceScale: {
        borderColor: 'rgba(148, 163, 184, 0.16)',
      },
      timeScale: {
        borderColor: 'rgba(148, 163, 184, 0.16)',
      },
    });

    const series = chart.addSeries(AreaSeries, {
      lineColor: '#10b981',
      topColor: 'rgba(16, 185, 129, 0.30)',
      bottomColor: 'rgba(16, 185, 129, 0.02)',
      lineWidth: 2,
    });

    series.setData(
      points.map((p) => ({
        time: p.snapshotDate as Time,
        value: Number(p.totalEquityInr),
      }))
    );
    chart.timeScale().fitContent();

    const ro = new ResizeObserver(() => {
      if (el.clientWidth > 0) {
        chart.applyOptions({ width: el.clientWidth });
      }
    });
    ro.observe(el);

    return () => {
      ro.disconnect();
      chart.remove();
    };
  }, [points, height]);

  return <div ref={containerRef} className="w-full" style={{ height }} data-testid="portfolio-history-chart" />;
};
