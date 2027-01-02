import React, { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, AlertCircle, RotateCw } from 'lucide-react';
import { apiRequest } from '../services/api';
import type { InstrumentDetailPayload } from '../types';
import { CandlestickChart } from '../components/charts/CandlestickChart';
import { formatPct, formatPrice, freshnessBadgeClass } from '../utils/format';

export const InstrumentDetailPage: React.FC = () => {
  const { exchange = '', symbol = '' } = useParams();
  const [detail, setDetail] = useState<InstrumentDetailPayload | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(() => {
    if (!exchange || !symbol) return;
    setLoading(true);
    setError(null);
    apiRequest<InstrumentDetailPayload>(
      `/markets/instruments/${encodeURIComponent(exchange)}/${encodeURIComponent(symbol)}/detail`
    )
      .then(setDetail)
      .catch((err) => setError(err instanceof Error ? err.message : 'Unable to load instrument details'))
      .finally(() => setLoading(false));
  }, [exchange, symbol]);

  useEffect(() => {
    load();
  }, [load]);

  if (loading) {
    return (
      <div className="space-y-4">
        <Link to="/markets" className="inline-flex items-center gap-1.5 text-xs text-slate-400 hover:text-slate-200">
          <ArrowLeft className="w-3.5 h-3.5" /> Back to Markets
        </Link>
        <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-10 text-center text-xs text-slate-400">
          Loading instrument intelligence...
        </div>
      </div>
    );
  }

  if (error || !detail) {
    return (
      <div className="space-y-4">
        <Link to="/markets" className="inline-flex items-center gap-1.5 text-xs text-slate-400 hover:text-slate-200">
          <ArrowLeft className="w-3.5 h-3.5" /> Back to Markets
        </Link>
        <div role="alert" className="rounded-lg border border-rose-500/30 bg-rose-500/10 p-5 flex items-center justify-between gap-3 text-xs text-rose-300">
          <span className="inline-flex items-center gap-2">
            <AlertCircle className="w-4 h-4 shrink-0" />
            {error || 'Instrument unavailable'}
          </span>
          <button
            type="button"
            onClick={load}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded bg-rose-500/20 hover:bg-rose-500/30 text-rose-200 font-medium"
          >
            <RotateCw className="w-3.5 h-3.5" /> Retry
          </button>
        </div>
      </div>
    );
  }

  const pctNum = Number(detail.changePercent ?? 0);

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="space-y-1">
          <Link to="/markets" className="inline-flex items-center gap-1.5 text-xs text-slate-400 hover:text-slate-200">
            <ArrowLeft className="w-3.5 h-3.5" /> Back to Markets
          </Link>
          <div className="flex flex-wrap items-center gap-2">
            <h1 className="text-xl font-bold text-slate-100">{detail.symbol}</h1>
            <span className="text-sm text-slate-400">{detail.displayName}</span>
            <span className="px-2 py-0.5 rounded bg-slate-800 text-[10px] font-medium text-slate-300">{detail.exchangeCode}</span>
            <span className={`px-2 py-0.5 rounded border text-[10px] font-semibold ${freshnessBadgeClass(detail.freshness)}`}>
              {detail.freshness}
            </span>
          </div>
          <p className="text-[11px] text-slate-400">
            Provider: <span className="text-slate-200">{detail.providerCode}</span> · Session:{' '}
            <span className="text-slate-200">{detail.sessionStatus}</span> · Asset class:{' '}
            <span className="text-slate-200">{detail.assetClassCode}</span>
            {detail.sector ? ` · ${detail.sector}` : ''}
          </p>
        </div>
        <div className="text-right space-y-1">
          <div className="text-2xl font-bold tabular-nums text-slate-100">
            {detail.lastPrice != null ? formatPrice(detail.lastPrice, detail.currency) : '—'}
          </div>
          <div className={`text-xs font-semibold tabular-nums ${pctNum >= 0 ? 'text-emerald-400' : 'text-rose-400'}`}>
            {detail.changeAmount != null ? formatPrice(detail.changeAmount, detail.currency) : '—'} ({formatPct(detail.changePercent)})
          </div>
          {!detail.isIndex && detail.tradable && (
            <Link
              to={`/trading?symbol=${detail.symbol}&exchange=${detail.exchangeCode}`}
              className="inline-block mt-1 px-3 py-1 rounded-lg bg-emerald-500 hover:bg-emerald-400 text-slate-950 text-xs font-bold"
            >
              Trade Paper Order
            </Link>
          )}
        </div>
      </div>

      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
        <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-3">
          <div className="text-[10px] text-slate-400">Prev Close</div>
          <div className="font-semibold tabular-nums">{detail.previousClose != null ? formatPrice(detail.previousClose, detail.currency) : '—'}</div>
        </div>
        <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-3">
          <div className="text-[10px] text-slate-400">Day High / Low</div>
          <div className="font-semibold tabular-nums">
            {detail.dayHigh != null ? formatPrice(detail.dayHigh, detail.currency) : '—'} /{' '}
            {detail.dayLow != null ? formatPrice(detail.dayLow, detail.currency) : '—'}
          </div>
        </div>
        <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-3">
          <div className="text-[10px] text-slate-400">5D / 30D / 90D Return</div>
          <div className="font-semibold tabular-nums">
            {detail.performance.return5dPct != null ? formatPct(detail.performance.return5dPct) : '—'} /{' '}
            {detail.performance.return30dPct != null ? formatPct(detail.performance.return30dPct) : '—'} /{' '}
            {detail.performance.return90dPct != null ? formatPct(detail.performance.return90dPct) : '—'}
          </div>
        </div>
        <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-3">
          <div className="text-[10px] text-slate-400">Fundamentals</div>
          <div className="font-semibold text-amber-300">{detail.fundamentalsStatus}</div>
        </div>
      </div>

      {detail.depthSummary && (
        <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-3 flex flex-wrap items-center justify-between gap-2 text-xs">
          <div className="flex items-center gap-2">
            <span className="font-semibold">Depth Snapshot</span>
            <span className="px-1.5 py-0.5 rounded bg-amber-500/15 text-amber-300 border border-amber-500/30 text-[10px] font-semibold">
              {detail.depthSummary.source}
            </span>
            <span className="px-1.5 py-0.5 rounded bg-slate-800 text-[10px]">{detail.depthSummary.liquidityTier}</span>
          </div>
          <div className="text-slate-300 tabular-nums">
            Bid: {formatPrice(detail.depthSummary.bestBid, detail.currency)} · Ask: {formatPrice(detail.depthSummary.bestAsk, detail.currency)} · Spread:{' '}
            {Number(detail.depthSummary.spreadBps).toFixed(2)} bps
          </div>
        </div>
      )}

      <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 space-y-2">
        <div className="flex items-center justify-between">
          <h2 className="text-sm font-semibold">Historical Price Chart (1D)</h2>
          <span className="px-2 py-0.5 rounded bg-slate-800 text-[10px] text-slate-300">{detail.candleSource}</span>
        </div>
        {detail.candles.length > 0 ? (
          <CandlestickChart candles={detail.candles} height={360} />
        ) : (
          <div className="py-12 text-center text-xs text-slate-500">No historical OHLCV candles available for this instrument.</div>
        )}
      </div>
    </div>
  );
};
