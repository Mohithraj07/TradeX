import React, { useEffect, useState } from 'react';
import { apiRequest } from '../services/api';
import { formatINR } from '../utils/format';

interface AnalyticsData {
  totalTrades: number;
  closedTrades: number;
  winningTrades: number;
  losingTrades: number;
  winRatePct: number;
  grossProfitInr: number;
  grossLossInr: number;
  profitFactor: number;
  totalChargesInr: number;
}

export const AnalyticsPage: React.FC = () => {
  const [data, setData] = useState<AnalyticsData | null>(null);
  useEffect(() => {
    apiRequest<AnalyticsData>('/analytics/performance').then(setData).catch(() => {});
  }, []);

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-lg font-semibold">Trading Analytics</h1>
        <p className="text-xs text-slate-400">Calculated directly from your verified simulated trade fills</p>
      </div>
      <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
        {[
          ['Total Trades', data?.totalTrades ?? 0],
          ['Win Rate', `${data?.winRatePct ?? 0}%`],
          ['Profit Factor', data?.profitFactor ?? 0],
          ['Total Charges', formatINR(data?.totalChargesInr)],
          ['Winning Trades', data?.winningTrades ?? 0],
          ['Losing Trades', data?.losingTrades ?? 0],
          ['Gross Profit', formatINR(data?.grossProfitInr)],
          ['Gross Loss', formatINR(data?.grossLossInr)],
        ].map(([label, val]) => (
          <div key={String(label)} className="rounded-lg border border-slate-800 bg-slate-900/60 p-4">
            <div className="text-xs text-slate-400">{label}</div>
            <div className="text-lg font-bold tabular-nums mt-1">{val}</div>
          </div>
        ))}
      </div>
    </div>
  );
};
