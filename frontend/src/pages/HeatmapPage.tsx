import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { apiRequest } from '../services/api';
import { formatPct, formatPrice } from '../utils/format';

interface HeatItem {
  symbol: string;
  name: string;
  exchangeCode: string;
  sector: string;
  currency: string;
  lastPrice: number;
  changePercent: number;
  freshness: string;
}

export const HeatmapPage: React.FC = () => {
  const [items, setItems] = useState<HeatItem[]>([]);
  const [exchange, setExchange] = useState('');

  useEffect(() => {
    const q = exchange ? `?exchange=${exchange}` : '';
    apiRequest<HeatItem[]>(`/market/heatmap${q}`).then(setItems).catch(() => {});
  }, [exchange]);

  const tileColor = (pct: number) => {
    if (pct >= 1.5) return 'bg-emerald-600/80 border-emerald-400/50 text-white';
    if (pct > 0) return 'bg-emerald-500/25 border-emerald-500/40 text-emerald-100';
    if (pct <= -1.5) return 'bg-rose-600/80 border-rose-400/50 text-white';
    if (pct < 0) return 'bg-rose-500/25 border-rose-500/40 text-rose-100';
    return 'bg-slate-800/70 border-slate-700 text-slate-200';
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-lg font-semibold">Interactive Market Heatmap</h1>
          <p className="text-xs text-slate-400">Performance tiles across NSE, BSE, NASDAQ, NYSE, and Crypto</p>
        </div>
        <div className="flex gap-1.5">
          {['', 'NSE', 'BSE', 'NASDAQ', 'NYSE', 'CRYPTO'].map((ex) => (
            <button key={ex || 'ALL'} onClick={() => setExchange(ex)}
              className={`px-2.5 py-1 rounded text-xs font-medium ${exchange === ex ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/40' : 'bg-slate-900 text-slate-400 border border-slate-800'}`}>
              {ex || 'ALL'}
            </button>
          ))}
        </div>
      </div>

      <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 gap-2.5">
        {items.map((it) => {
          const pct = Number(it.changePercent ?? 0);
          return (
            <Link key={`${it.exchangeCode}-${it.symbol}`}
              to={`/trading?symbol=${it.symbol}&exchange=${it.exchangeCode}`}
              className={`rounded-lg border p-3.5 transition-transform hover:scale-[1.02] ${tileColor(pct)}`}>
              <div className="flex items-center justify-between text-[10px] opacity-80">
                <span>{it.exchangeCode}</span>
                <span>{it.sector}</span>
              </div>
              <div className="text-sm font-bold mt-1">{it.symbol}</div>
              <div className="text-xs tabular-nums mt-0.5">{formatPrice(it.lastPrice, it.currency)}</div>
              <div className="text-xs font-bold tabular-nums mt-1">{formatPct(pct)}</div>
            </Link>
          );
        })}
      </div>
    </div>
  );
};
