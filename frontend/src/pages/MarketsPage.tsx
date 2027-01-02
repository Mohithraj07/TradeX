import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Search } from 'lucide-react';
import { apiRequest } from '../services/api';
import type { InstrumentView } from '../types';
import { formatPct, formatPrice, freshnessBadgeClass } from '../utils/format';
import { MarketProvidersPanel } from '../components/market/MarketProvidersPanel';

export const MarketsPage: React.FC = () => {
  const [items, setItems] = useState<InstrumentView[]>([]);
  const [exchange, setExchange] = useState('ALL');
  const [q, setQ] = useState('');

  useEffect(() => {
    apiRequest<InstrumentView[]>('/instruments').then(setItems).catch(() => {});
  }, []);

  const filtered = items.filter((i) => {
    const okEx = exchange === 'ALL' || i.exchangeCode === exchange;
    const okQ = !q || i.symbol.toLowerCase().includes(q.toLowerCase()) || i.displayName.toLowerCase().includes(q.toLowerCase());
    return okEx && okQ;
  });

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-lg font-semibold">Markets &amp; Instrument Explorer</h1>
          <p className="text-xs text-slate-400">Browse NSE, BSE, NASDAQ, NYSE, and Cryptocurrency spot instruments</p>
        </div>
        <div className="flex items-center gap-2">
          <div className="relative">
            <label htmlFor="markets-search" className="sr-only">Filter symbol or name</label>
            <Search className="w-3.5 h-3.5 text-slate-500 absolute left-2.5 top-2.5" aria-hidden="true" />
            <input id="markets-search" name="marketsSearch" type="search" autoComplete="off" value={q} onChange={(e) => setQ(e.target.value)} placeholder="Filter symbol or name..."
              className="rounded-lg bg-slate-900 border border-slate-700 pl-8 pr-3 py-1.5 text-xs focus:outline-none focus:border-emerald-500" />
          </div>
          <div className="flex gap-1">
            {['ALL', 'NSE', 'BSE', 'NASDAQ', 'NYSE', 'CRYPTO'].map((ex) => (
              <button key={ex} onClick={() => setExchange(ex)}
                className={`px-2.5 py-1.5 rounded-lg text-xs font-medium ${exchange === ex ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/40' : 'bg-slate-900 text-slate-400 border border-slate-800'}`}>
                {ex}
              </button>
            ))}
          </div>
        </div>
      </div>

      <div className="rounded-lg border border-slate-800 bg-slate-900/50 overflow-x-auto">
        <table className="w-full text-xs">
          <thead className="bg-slate-950/70 text-slate-400">
            <tr>
              <th className="text-left px-4 py-2.5">Symbol</th>
              <th className="text-left px-4 py-2.5">Name</th>
              <th className="text-left px-4 py-2.5">Exchange</th>
              <th className="text-left px-4 py-2.5">Sector</th>
              <th className="text-right px-4 py-2.5">Last Price</th>
              <th className="text-right px-4 py-2.5">Change %</th>
              <th className="text-center px-4 py-2.5">Data Mode</th>
              <th className="text-right px-4 py-2.5">Action</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-800/70">
            {filtered.map((i) => (
              <tr key={i.id} className="hover:bg-slate-800/40">
                <td className="px-4 py-2.5 font-semibold text-slate-100">{i.symbol}</td>
                <td className="px-4 py-2.5 text-slate-300">{i.displayName}</td>
                <td className="px-4 py-2.5 text-slate-400">{i.exchangeCode}</td>
                <td className="px-4 py-2.5 text-slate-400">{i.sector || '—'}</td>
                <td className="px-4 py-2.5 text-right tabular-nums text-slate-100">{formatPrice(i.lastPrice, i.currency)}</td>
                <td className={`px-4 py-2.5 text-right tabular-nums font-medium ${Number(i.changePercent ?? 0) >= 0 ? 'text-emerald-400' : 'text-rose-400'}`}>
                  {formatPct(i.changePercent)}
                </td>
                <td className="px-4 py-2.5 text-center">
                  <span className={`px-1.5 py-0.5 rounded border text-[10px] ${freshnessBadgeClass(i.freshness)}`}>{i.freshness}</span>
                </td>
                <td className="px-4 py-2.5 text-right">
                  {!i.isIndex ? (
                    <Link to={`/trading?symbol=${i.symbol}&exchange=${i.exchangeCode}`} className="text-emerald-400 hover:underline font-medium">
                      Trade
                    </Link>
                  ) : (
                    <span className="text-slate-600">Benchmark</span>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <MarketProvidersPanel />
    </div>
  );
};
