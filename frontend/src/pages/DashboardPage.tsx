import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { TrendingUp, TrendingDown, Wallet, Activity, ShieldAlert, ArrowRight } from 'lucide-react';
import { apiRequest } from '../services/api';
import type { InstrumentView, PortfolioSummary } from '../types';
import { formatINR, formatPct, formatPrice, freshnessBadgeClass } from '../utils/format';

export const DashboardPage: React.FC = () => {
  const [summary, setSummary] = useState<PortfolioSummary | null>(null);
  const [summaryError, setSummaryError] = useState<string>('');
  const [instruments, setInstruments] = useState<InstrumentView[]>([]);
  const [marketStatus, setMarketStatus] = useState<Record<string, { status: string; localTime: string; timezone: string }>>({});

  useEffect(() => {
    apiRequest<PortfolioSummary>('/portfolio')
      .then((data) => { setSummary(data); setSummaryError(''); })
      .catch((err) => { setSummary(null); setSummaryError(err instanceof Error ? err.message : 'Unable to load account'); });
    apiRequest<InstrumentView[]>('/instruments').then(setInstruments).catch(() => {});
    apiRequest<Record<string, { status: string; localTime: string; timezone: string }>>('/markets/status')
      .then(setMarketStatus)
      .catch(() => {});
  }, []);

  const tradable = instruments.filter((i) => !i.isIndex);
  const gainers = [...tradable].sort((a, b) => Number(b.changePercent ?? 0) - Number(a.changePercent ?? 0)).slice(0, 5);
  const losers = [...tradable].sort((a, b) => Number(a.changePercent ?? 0) - Number(b.changePercent ?? 0)).slice(0, 5);
  const pnlPositive = Number(summary?.totalPnlInr ?? 0) >= 0;

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-lg font-semibold text-slate-100">Dashboard</h1>
          <p className="text-xs text-slate-400">Account {summary?.accountNumber || '—'} • Base Currency INR • Paper Trading Only</p>
        </div>
        <Link to="/trading" className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg bg-emerald-500 hover:bg-emerald-400 text-slate-950 font-semibold text-xs">
          Open Trading Terminal <ArrowRight className="w-3.5 h-3.5" />
        </Link>
      </div>

      {/* KPI Cards */}
      {summaryError && (
        <div className="rounded-lg border border-rose-500/30 bg-rose-500/10 p-3 text-xs text-rose-300">
          {summaryError}
        </div>
      )}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-3">
        <div className="rounded-lg border border-slate-800 bg-slate-900/60 p-4">
          <div className="text-xs text-slate-400 flex items-center justify-between">Total Portfolio Equity <Wallet className="w-4 h-4 text-emerald-400" /></div>
          <div className="text-xl font-bold tabular-nums mt-1.5 text-slate-100">{summary ? formatINR(summary.totalEquityInr) : '—'}</div>
          <div className={`text-[11px] mt-1 tabular-nums ${summary ? (pnlPositive ? 'text-emerald-400' : 'text-rose-400') : 'text-slate-500'}`}>
            {summary ? `${formatPct(summary.overallReturnPct)} overall return` : 'Unavailable'}
          </div>
        </div>
        <div className="rounded-lg border border-slate-800 bg-slate-900/60 p-4">
          <div className="text-xs text-slate-400">Available Cash</div>
          <div className="text-xl font-bold tabular-nums mt-1.5 text-slate-100">{summary ? formatINR(summary.availableCash) : '—'}</div>
          <div className="text-[11px] mt-1 text-slate-500 tabular-nums">Reserved: {summary ? formatINR(summary.reservedCash) : '—'}</div>
        </div>
        <div className="rounded-lg border border-slate-800 bg-slate-900/60 p-4">
          <div className="text-xs text-slate-400">Invested Value (INR Eq.)</div>
          <div className="text-xl font-bold tabular-nums mt-1.5 text-slate-100">{summary ? formatINR(summary.investedValueInr) : '—'}</div>
          <div className="text-[11px] mt-1 text-slate-500">{summary ? `${summary.holdingsCount} active holdings` : '—'}</div>
        </div>
        <div className="rounded-lg border border-slate-800 bg-slate-900/60 p-4">
          <div className="text-xs text-slate-400 flex items-center justify-between">Total P&amp;L <Activity className="w-4 h-4 text-sky-400" /></div>
          <div className={`text-xl font-bold tabular-nums mt-1.5 ${summary ? (pnlPositive ? 'text-emerald-400' : 'text-rose-400') : 'text-slate-100'}`}>
            {summary ? formatINR(summary.totalPnlInr) : '—'}
          </div>
          <div className="text-[11px] mt-1 text-slate-500 tabular-nums">
            Realized: {summary ? formatINR(summary.realizedPnlInr) : '—'}
          </div>
        </div>
      </div>

      {/* Market Sessions */}
      <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-4">
        <div className="text-xs font-semibold text-slate-300 mb-3">Global Market Sessions</div>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-2.5">
          {Object.entries(marketStatus).map(([code, st]) => (
            <div key={code} className="rounded-md border border-slate-800 bg-slate-950 p-2.5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold text-slate-200">{code}</span>
                <span className={`px-1.5 py-0.5 rounded text-[10px] font-semibold ${st.status === 'OPEN' ? 'bg-emerald-500/15 text-emerald-400' : 'bg-slate-800 text-slate-400'}`}>
                  {st.status}
                </span>
              </div>
              <div className="text-[11px] text-slate-500 mt-1 tabular-nums">
                {code === 'CRYPTO' ? '24/7 UTC' : `${st.localTime?.slice(0, 8)} • ${st.timezone}`}
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Gainers & Losers */}
      <div className="grid lg:grid-cols-2 gap-4">
        <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-4">
          <div className="flex items-center gap-1.5 text-xs font-semibold text-emerald-400 mb-3">
            <TrendingUp className="w-4 h-4" /> Top Gainers
          </div>
          <div className="divide-y divide-slate-800/70">
            {gainers.map((i) => (
              <Link key={i.id} to={`/trading?symbol=${i.symbol}&exchange=${i.exchangeCode}`}
                className="flex items-center justify-between py-2 hover:bg-slate-800/40 px-2 rounded">
                <div>
                  <div className="text-xs font-semibold text-slate-200">{i.symbol} <span className="text-[10px] text-slate-500">{i.exchangeCode}</span></div>
                  <div className="text-[11px] text-slate-500">{i.displayName}</div>
                </div>
                <div className="text-right">
                  <div className="text-xs tabular-nums text-slate-100">{formatPrice(i.lastPrice, i.currency)}</div>
                  <div className="text-[11px] tabular-nums text-emerald-400">{formatPct(i.changePercent)}</div>
                </div>
              </Link>
            ))}
          </div>
        </div>

        <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-4">
          <div className="flex items-center gap-1.5 text-xs font-semibold text-rose-400 mb-3">
            <TrendingDown className="w-4 h-4" /> Top Losers
          </div>
          <div className="divide-y divide-slate-800/70">
            {losers.map((i) => (
              <Link key={i.id} to={`/trading?symbol=${i.symbol}&exchange=${i.exchangeCode}`}
                className="flex items-center justify-between py-2 hover:bg-slate-800/40 px-2 rounded">
                <div>
                  <div className="text-xs font-semibold text-slate-200">{i.symbol} <span className="text-[10px] text-slate-500">{i.exchangeCode}</span></div>
                  <div className="text-[11px] text-slate-500">{i.displayName}</div>
                </div>
                <div className="text-right">
                  <div className="text-xs tabular-nums text-slate-100">{formatPrice(i.lastPrice, i.currency)}</div>
                  <div className="text-[11px] tabular-nums text-rose-400">{formatPct(i.changePercent)}</div>
                </div>
              </Link>
            ))}
          </div>
        </div>
      </div>

      <div className="rounded-lg border border-amber-500/20 bg-amber-500/5 p-3 text-[11px] text-amber-200/90 flex items-center gap-2">
        <ShieldAlert className="w-4 h-4 shrink-0 text-amber-400" />
        <span>
          Data transparency: Crypto quotes attempt free Coinbase public spot API (`LIVE`), while equities/indices display clearly tagged{' '}
          <span className={`px-1.5 py-0.5 rounded border text-[10px] ${freshnessBadgeClass('SIMULATED')}`}>SIMULATED</span>{' '}
          data when free real-time exchange feeds are unavailable. Never treated as real brokerage quotes.
        </span>
      </div>
    </div>
  );
};
