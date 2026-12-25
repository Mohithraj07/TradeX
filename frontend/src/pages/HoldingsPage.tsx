import React, { useEffect, useState } from 'react';
import { apiRequest } from '../services/api';
import type { HoldingRecord, PortfolioSummary } from '../types';
import { formatINR, formatPct, formatPrice, freshnessBadgeClass } from '../utils/format';

export const HoldingsPage: React.FC = () => {
  const [summary, setSummary] = useState<PortfolioSummary | null>(null);
  const [holdings, setHoldings] = useState<HoldingRecord[]>([]);

  useEffect(() => {
    apiRequest<PortfolioSummary>('/portfolio').then(setSummary).catch(() => {});
    apiRequest<HoldingRecord[]>('/portfolio/holdings').then(setHoldings).catch(() => {});
  }, []);

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-lg font-semibold">Portfolio &amp; Holdings</h1>
        <p className="text-xs text-slate-400">Multi-currency valuation preserving native trade currency &amp; INR-equivalent P&amp;L</p>
      </div>

      <div className="grid grid-cols-2 lg:grid-cols-4 gap-3">
        <div className="rounded-lg border border-slate-800 bg-slate-900/60 p-3.5">
          <div className="text-xs text-slate-400">Total Equity</div>
          <div className="text-lg font-bold tabular-nums mt-1">{formatINR(summary?.totalEquityInr)}</div>
        </div>
        <div className="rounded-lg border border-slate-800 bg-slate-900/60 p-3.5">
          <div className="text-xs text-slate-400">Invested (INR)</div>
          <div className="text-lg font-bold tabular-nums mt-1">{formatINR(summary?.investedValueInr)}</div>
        </div>
        <div className="rounded-lg border border-slate-800 bg-slate-900/60 p-3.5">
          <div className="text-xs text-slate-400">Unrealized P&amp;L</div>
          <div className={`text-lg font-bold tabular-nums mt-1 ${Number(summary?.unrealizedPnlInr ?? 0) >= 0 ? 'text-emerald-400' : 'text-rose-400'}`}>
            {formatINR(summary?.unrealizedPnlInr)}
          </div>
        </div>
        <div className="rounded-lg border border-slate-800 bg-slate-900/60 p-3.5">
          <div className="text-xs text-slate-400">Realized P&amp;L</div>
          <div className={`text-lg font-bold tabular-nums mt-1 ${Number(summary?.realizedPnlInr ?? 0) >= 0 ? 'text-emerald-400' : 'text-rose-400'}`}>
            {formatINR(summary?.realizedPnlInr)}
          </div>
        </div>
      </div>

      <div className="rounded-lg border border-slate-800 bg-slate-900/50 overflow-x-auto">
        <table className="w-full text-xs">
          <thead className="bg-slate-950/70 text-slate-400">
            <tr>
              <th className="text-left px-3 py-2.5">Instrument</th>
              <th className="text-right px-3 py-2.5">Qty</th>
              <th className="text-right px-3 py-2.5">Avg Buy</th>
              <th className="text-right px-3 py-2.5">LTP</th>
              <th className="text-right px-3 py-2.5">FX Rate</th>
              <th className="text-right px-3 py-2.5">Invested (INR)</th>
              <th className="text-right px-3 py-2.5">Current (INR)</th>
              <th className="text-right px-3 py-2.5">Unrealized P&amp;L</th>
              <th className="text-center px-3 py-2.5">Data</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-800/70">
            {holdings.map((h) => (
              <tr key={h.id}>
                <td className="px-3 py-2.5 font-semibold">{h.symbol} <span className="text-[10px] text-slate-500">{h.exchangeCode}</span></td>
                <td className="px-3 py-2.5 text-right tabular-nums">{h.quantity}</td>
                <td className="px-3 py-2.5 text-right tabular-nums">{formatPrice(h.avgBuyPrice, h.currency)}</td>
                <td className="px-3 py-2.5 text-right tabular-nums">{formatPrice(h.lastPrice, h.currency)}</td>
                <td className="px-3 py-2.5 text-right tabular-nums text-slate-400">{Number(h.currentFxRate).toFixed(2)}</td>
                <td className="px-3 py-2.5 text-right tabular-nums">{formatINR(h.investedAmountInr)}</td>
                <td className="px-3 py-2.5 text-right tabular-nums">{formatINR(h.currentValueInr)}</td>
                <td className={`px-3 py-2.5 text-right tabular-nums font-semibold ${Number(h.unrealizedPnlInr) >= 0 ? 'text-emerald-400' : 'text-rose-400'}`}>
                  {formatINR(h.unrealizedPnlInr)} ({formatPct(h.returnPct)})
                </td>
                <td className="px-3 py-2.5 text-center">
                  <span className={`px-1.5 py-0.5 rounded border text-[10px] ${freshnessBadgeClass(h.freshness)}`}>{h.freshness}</span>
                </td>
              </tr>
            ))}
            {holdings.length === 0 && <tr><td colSpan={9} className="text-center py-8 text-slate-500">No holdings yet. Buy an instrument from the Trading Terminal.</td></tr>}
          </tbody>
        </table>
      </div>
    </div>
  );
};
