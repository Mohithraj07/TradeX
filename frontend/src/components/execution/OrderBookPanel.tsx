import React, { useEffect, useState } from 'react';
import { Layers, Info } from 'lucide-react';
import { apiRequest } from '../../services/api';
import type { MarketDepthResponse } from '../../types';
import { formatPrice } from '../../utils/format';

interface OrderBookPanelProps {
  symbol: string;
  exchangeCode: string;
  currency: string;
  scenario?: string;
  onScenarioChange?: (scenario: string) => void;
  onSelectPrice?: (price: number) => void;
  refreshTrigger?: number;
}

const SCENARIOS = ['NORMAL', 'VOLATILE', 'THIN_LIQUIDITY', 'ZERO_SLIPPAGE'] as const;

export const OrderBookPanel: React.FC<OrderBookPanelProps> = ({
  symbol,
  exchangeCode,
  currency,
  scenario = 'NORMAL',
  onScenarioChange,
  onSelectPrice,
  refreshTrigger = 0,
}) => {
  const [depth, setDepth] = useState<MarketDepthResponse | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!symbol || !exchangeCode) return;
    let active = true;
    setLoading(true);
    setError(null);
    apiRequest<MarketDepthResponse>(
      `/markets/depth/${encodeURIComponent(symbol)}?exchange=${encodeURIComponent(exchangeCode)}&scenario=${encodeURIComponent(scenario)}`
    )
      .then((res) => {
        if (active) setDepth(res);
      })
      .catch((err) => {
        if (active) setError(err instanceof Error ? err.message : 'Depth unavailable');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => { active = false; };
  }, [symbol, exchangeCode, scenario, refreshTrigger]);

  const maxQty = depth
    ? Math.max(
        1,
        ...depth.bids.map((b) => Number(b.remainingQuantity)),
        ...depth.asks.map((a) => Number(a.remainingQuantity))
      )
    : 1;

  const reversedAsks = depth ? [...depth.asks].sort((a, b) => b.levelIndex - a.levelIndex) : [];

  return (
    <div className="rounded-lg border border-slate-800 bg-slate-900/60 p-3 space-y-2.5" data-testid="order-book-panel">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-1.5">
          <Layers className="w-3.5 h-3.5 text-sky-400" />
          <h3 className="text-xs font-semibold">Order Book (L2)</h3>
          <span
            className="px-1.5 py-0.5 rounded text-[9px] font-semibold bg-amber-500/15 text-amber-300 border border-amber-500/30"
            title={depth?.disclaimer || 'Synthetic 5-level order book for paper-trading simulation only.'}
          >
            {depth?.source || 'SIMULATED_DEPTH'}
          </span>
        </div>
        <div className="flex items-center gap-1.5">
          {depth?.liquidityTier && (
            <span className="px-1.5 py-0.5 rounded text-[9px] font-medium bg-slate-800 text-slate-300">
              {depth.liquidityTier}
            </span>
          )}
          {onScenarioChange && (
            <label className="sr-only" htmlFor="exec-scenario-select">Execution scenario</label>
          )}
          {onScenarioChange && (
            <select
              id="exec-scenario-select"
              name="executionScenario"
              value={scenario}
              onChange={(e) => onScenarioChange(e.target.value)}
              className="text-[10px] rounded border border-slate-700 bg-slate-950 text-slate-200 px-1.5 py-0.5"
            >
              {SCENARIOS.map((sc) => (
                <option key={sc} value={sc}>{sc}</option>
              ))}
            </select>
          )}
        </div>
      </div>

      {loading && !depth && (
        <div className="text-[11px] text-slate-400 py-4 text-center">Loading simulated depth...</div>
      )}
      {error && (
        <div className="text-[11px] text-rose-400 py-3 text-center">{error}</div>
      )}

      {depth && (
        <>
          <div className="grid grid-cols-3 text-[10px] text-slate-400 px-1">
            <span>Price</span>
            <span className="text-right">Avail / Total</span>
            <span className="text-right">Orders</span>
          </div>

          <div className="space-y-0.5">
            {reversedAsks.map((a) => {
              const pct = Math.min(100, (Number(a.remainingQuantity) / maxQty) * 100);
              return (
                <button
                  key={`ask-${a.levelIndex}`}
                  type="button"
                  onClick={() => onSelectPrice?.(Number(a.price))}
                  className="relative w-full grid grid-cols-3 text-[11px] px-1.5 py-1 rounded hover:bg-slate-800/70 transition-colors overflow-hidden text-left"
                >
                  <span
                    className="absolute inset-y-0 right-0 bg-rose-500/15 pointer-events-none"
                    style={{ width: `${pct}%` }}
                  />
                  <span className="relative text-rose-400 font-medium tabular-nums">
                    {formatPrice(a.price, currency)}
                  </span>
                  <span className="relative text-right tabular-nums text-slate-200">
                    {Number(a.remainingQuantity).toLocaleString(undefined, { maximumFractionDigits: 4 })}
                    <span className="text-slate-500 text-[9px]">
                      /{Number(a.quantity).toLocaleString(undefined, { maximumFractionDigits: 4 })}
                    </span>
                  </span>
                  <span className="relative text-right tabular-nums text-slate-400">{a.orderCount}</span>
                </button>
              );
            })}
          </div>

          <div className="flex items-center justify-between px-2 py-1 rounded bg-slate-950/70 border border-slate-800 text-[10px]">
            <span className="text-slate-400">
              Ref: <span className="text-slate-200 tabular-nums">{formatPrice(depth.referencePrice, currency)}</span>
            </span>
            <span className="text-sky-300 tabular-nums">
              Spread: {formatPrice(depth.spread, currency)} ({Number(depth.spreadBps).toFixed(2)} bps)
            </span>
          </div>

          <div className="space-y-0.5">
            {depth.bids.map((b) => {
              const pct = Math.min(100, (Number(b.remainingQuantity) / maxQty) * 100);
              return (
                <button
                  key={`bid-${b.levelIndex}`}
                  type="button"
                  onClick={() => onSelectPrice?.(Number(b.price))}
                  className="relative w-full grid grid-cols-3 text-[11px] px-1.5 py-1 rounded hover:bg-slate-800/70 transition-colors overflow-hidden text-left"
                >
                  <span
                    className="absolute inset-y-0 right-0 bg-emerald-500/15 pointer-events-none"
                    style={{ width: `${pct}%` }}
                  />
                  <span className="relative text-emerald-400 font-medium tabular-nums">
                    {formatPrice(b.price, currency)}
                  </span>
                  <span className="relative text-right tabular-nums text-slate-200">
                    {Number(b.remainingQuantity).toLocaleString(undefined, { maximumFractionDigits: 4 })}
                    <span className="text-slate-500 text-[9px]">
                      /{Number(b.quantity).toLocaleString(undefined, { maximumFractionDigits: 4 })}
                    </span>
                  </span>
                  <span className="relative text-right tabular-nums text-slate-400">{b.orderCount}</span>
                </button>
              );
            })}
          </div>

          <div className="flex items-start gap-1 text-[9px] text-slate-500 pt-0.5">
            <Info className="w-3 h-3 shrink-0 mt-0.5" />
            <span>{depth.disclaimer}</span>
          </div>
        </>
      )}
    </div>
  );
};
