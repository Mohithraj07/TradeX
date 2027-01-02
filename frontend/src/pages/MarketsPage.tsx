import React, { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { Search, TrendingUp, TrendingDown, Activity, AlertCircle } from 'lucide-react';
import { apiRequest } from '../services/api';
import type { InstrumentView, MarketMoverItem, MarketMoversPayload, MarketOverviewPayload } from '../types';
import { formatPct, formatPrice, freshnessBadgeClass } from '../utils/format';
import { MarketProvidersPanel } from '../components/market/MarketProvidersPanel';

export const MarketsPage: React.FC = () => {
  const [items, setItems] = useState<InstrumentView[]>([]);
  const [overview, setOverview] = useState<MarketOverviewPayload | null>(null);
  const [movers, setMovers] = useState<MarketMoversPayload | null>(null);
  const [moverTab, setMoverTab] = useState<'GAINERS' | 'LOSERS' | 'VOLUME'>('GAINERS');
  const [overviewError, setOverviewError] = useState<string | null>(null);
  const [moversError, setMoversError] = useState<string | null>(null);
  const [exchange, setExchange] = useState('ALL');
  const [q, setQ] = useState('');
  const skipInitialMoversFetch = useRef(true);

  const loadAll = () => {
    setOverviewError(null);
    apiRequest<InstrumentView[]>('/instruments').then(setItems).catch(() => {});
    apiRequest<MarketOverviewPayload>('/markets/overview')
      .then((res) => {
        setOverview(res);
        if (exchange === 'ALL') {
          setMovers(res.movers);
          setMoversError(null);
        }
      })
      .catch((err) => setOverviewError(err instanceof Error ? err.message : 'Unable to load market overview'));
  };

  const loadMovers = (targetExchange: string) => {
    setMoversError(null);
    apiRequest<MarketMoversPayload>(`/markets/movers?exchange=${encodeURIComponent(targetExchange)}&limit=5`)
      .then(setMovers)
      .catch((err) => setMoversError(err instanceof Error ? err.message : 'Unable to load market movers'));
  };

  useEffect(() => {
    loadAll();
  }, []);

  useEffect(() => {
    if (skipInitialMoversFetch.current) {
      skipInitialMoversFetch.current = false;
      return;
    }
    loadMovers(exchange);
  }, [exchange]);

  const filtered = items.filter((i) => {
    const okEx = exchange === 'ALL' || i.exchangeCode === exchange;
    const okQ = !q || i.symbol.toLowerCase().includes(q.toLowerCase()) || i.displayName.toLowerCase().includes(q.toLowerCase());
    return okEx && okQ;
  });

  const activeMovers: MarketMoverItem[] = movers
    ? moverTab === 'GAINERS'
      ? movers.topGainers
      : moverTab === 'LOSERS'
        ? movers.topLosers
        : movers.volumeLeaders
    : [];

  const renderIndexCard = (idx: MarketMoverItem) => {
    const pct = Number(idx.changePercent ?? 0);
    return (
      <Link
        key={`${idx.exchangeCode}-${idx.symbol}`}
        to={`/markets/${idx.exchangeCode}/${idx.symbol}`}
        className="rounded-lg border border-slate-800 bg-slate-900/60 hover:border-slate-700 p-3 space-y-1 transition-colors"
      >
        <div className="flex items-center justify-between gap-2">
          <span className="text-xs font-bold text-slate-100">{idx.symbol}</span>
          <span className={`px-1.5 py-0.5 rounded border text-[9px] font-semibold ${freshnessBadgeClass(idx.freshness)}`}>
            {idx.freshness}
          </span>
        </div>
        <div className="text-[10px] text-slate-400 truncate">{idx.displayName}</div>
        <div className="flex items-baseline justify-between pt-1">
          <span className="text-sm font-semibold tabular-nums text-slate-100">
            {idx.lastPrice != null ? formatPrice(idx.lastPrice, idx.currency) : '—'}
          </span>
          <span className={`text-[11px] font-semibold tabular-nums ${pct >= 0 ? 'text-emerald-400' : 'text-rose-400'}`}>
            {formatPct(idx.changePercent)}
          </span>
        </div>
      </Link>
    );
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-lg font-semibold">Markets &amp; Market Intelligence</h1>
          <p className="text-xs text-slate-400">
            NSE, BSE, NASDAQ, NYSE &amp; Cryptocurrency overview, movers, instrument details &amp; provenance
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <div className="relative">
            <label htmlFor="markets-search" className="sr-only">Filter symbol or name</label>
            <Search className="w-3.5 h-3.5 text-slate-500 absolute left-2.5 top-2.5" aria-hidden="true" />
            <input
              id="markets-search"
              name="marketsSearch"
              type="search"
              autoComplete="off"
              value={q}
              onChange={(e) => setQ(e.target.value)}
              placeholder="Filter symbol or name..."
              className="rounded-lg bg-slate-900 border border-slate-700 pl-8 pr-3 py-1.5 text-xs focus:outline-none focus:border-emerald-500"
            />
          </div>
          <div className="flex gap-1">
            {['ALL', 'NSE', 'BSE', 'NASDAQ', 'NYSE', 'CRYPTO'].map((ex) => (
              <button
                key={ex}
                type="button"
                onClick={() => setExchange(ex)}
                className={`px-2.5 py-1.5 rounded-lg text-xs font-medium ${exchange === ex ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/40' : 'bg-slate-900 text-slate-400 border border-slate-800'}`}
              >
                {ex}
              </button>
            ))}
          </div>
        </div>
      </div>

      {overviewError && (
        <div role="alert" className="rounded-lg border border-rose-500/30 bg-rose-500/10 p-3 flex items-center justify-between text-xs text-rose-300">
          <span className="inline-flex items-center gap-2"><AlertCircle className="w-4 h-4" />{overviewError}</span>
          <button type="button" onClick={loadAll} className="px-2.5 py-1 rounded bg-rose-500/20 hover:bg-rose-500/30 font-medium">Retry</button>
        </div>
      )}

      {overview && (
        <div className="space-y-3">
          <div>
            <h2 className="text-xs font-semibold text-slate-400 uppercase tracking-wider mb-2">Indian Benchmarks (NSE / BSE)</h2>
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
              {overview.indianIndices.map(renderIndexCard)}
            </div>
          </div>
          <div>
            <h2 className="text-xs font-semibold text-slate-400 uppercase tracking-wider mb-2">US Benchmarks (NYSE / NASDAQ)</h2>
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
              {overview.usIndices.map(renderIndexCard)}
            </div>
          </div>
          <p className="text-[10px] text-slate-500">{overview.disclaimer}</p>
        </div>
      )}

      {/* Market Movers */}
      <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h2 className="text-sm font-semibold">Market Movers ({exchange})</h2>
          <div className="flex gap-1 text-xs">
            <button
              type="button"
              onClick={() => setMoverTab('GAINERS')}
              className={`inline-flex items-center gap-1 px-2.5 py-1 rounded ${moverTab === 'GAINERS' ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/40' : 'bg-slate-950 text-slate-400 border border-slate-800'}`}
            >
              <TrendingUp className="w-3 h-3" /> Gainers
            </button>
            <button
              type="button"
              onClick={() => setMoverTab('LOSERS')}
              className={`inline-flex items-center gap-1 px-2.5 py-1 rounded ${moverTab === 'LOSERS' ? 'bg-rose-500/20 text-rose-300 border border-rose-500/40' : 'bg-slate-950 text-slate-400 border border-slate-800'}`}
            >
              <TrendingDown className="w-3 h-3" /> Losers
            </button>
            <button
              type="button"
              onClick={() => setMoverTab('VOLUME')}
              className={`inline-flex items-center gap-1 px-2.5 py-1 rounded ${moverTab === 'VOLUME' ? 'bg-sky-500/20 text-sky-300 border border-sky-500/40' : 'bg-slate-950 text-slate-400 border border-slate-800'}`}
            >
              <Activity className="w-3 h-3" /> Most Active
            </button>
          </div>
        </div>
        {moversError && (
          <div role="alert" className="rounded border border-rose-500/30 bg-rose-500/10 p-3 flex items-center justify-between text-xs text-rose-300">
            <span className="inline-flex items-center gap-2"><AlertCircle className="w-3.5 h-3.5" />{moversError}</span>
            <button type="button" onClick={() => loadMovers(exchange)} className="px-2 py-1 rounded bg-rose-500/20 hover:bg-rose-500/30 font-medium">Retry</button>
          </div>
        )}
        {!moversError && (movers?.status === 'INSUFFICIENT_DATA' || activeMovers.length === 0) ? (
          <div className="py-4 text-center text-xs text-slate-500">No eligible movers for the selected filter.</div>
        ) : (
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-2">
            {activeMovers.map((m) => (
              <Link
                key={`${m.exchangeCode}-${m.symbol}`}
                to={`/markets/${m.exchangeCode}/${m.symbol}`}
                className="rounded border border-slate-800 bg-slate-950/60 hover:border-slate-700 p-2.5 text-xs space-y-1"
              >
                <div className="flex items-center justify-between">
                  <span className="font-semibold text-slate-100">{m.symbol}</span>
                  <span className="text-[9px] text-slate-500">{m.exchangeCode}</span>
                </div>
                <div className="flex items-baseline justify-between">
                  <span className="tabular-nums text-slate-200">{m.lastPrice != null ? formatPrice(m.lastPrice, m.currency) : '—'}</span>
                  <span className={`tabular-nums font-semibold ${Number(m.changePercent ?? 0) >= 0 ? 'text-emerald-400' : 'text-rose-400'}`}>
                    {formatPct(m.changePercent)}
                  </span>
                </div>
                <div className="flex items-center justify-between text-[9px] text-slate-500">
                  <span>Vol: {m.volume != null ? Number(m.volume).toLocaleString() : '—'}</span>
                  <span>{m.freshness}</span>
                </div>
              </Link>
            ))}
          </div>
        )}
      </div>

      {/* Instrument Explorer */}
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
                <td className="px-4 py-2.5 font-semibold text-slate-100">
                  <Link to={`/markets/${i.exchangeCode}/${i.symbol}`} className="hover:text-emerald-400 hover:underline">
                    {i.symbol}
                  </Link>
                </td>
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
                <td className="px-4 py-2.5 text-right space-x-3">
                  <Link to={`/markets/${i.exchangeCode}/${i.symbol}`} className="text-sky-400 hover:underline">
                    Details
                  </Link>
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
