import React, { useCallback, useEffect, useState } from 'react';
import { AlertCircle, RotateCw, ShieldAlert } from 'lucide-react';
import { apiRequest } from '../services/api';
import { formatINR, formatPct, freshnessBadgeClass } from '../utils/format';

const PERIODS = ['1M', '3M', '6M', '1Y', 'ALL'] as const;

interface RiskSummary {
  period: string;
  dataProvenance: string;
  disclaimer: string;
  volatility: { status: string; observationCount: number; avgDailyReturnPct?: number; dailyStdDevPct?: number; annualizedVolatilityPct?: number; reason: string };
  drawdown: { status: string; observationCount: number; runningPeakInr?: number; currentDrawdownPct?: number; maxDrawdownPct?: number; maxDrawdownStartDate?: string; maxDrawdownTroughDate?: string; recoveryDate?: string; recoveryDurationDays?: number; reason: string };
  riskAdjusted: { sharpeStatus: string; sharpeRatio?: number; sortinoStatus: string; sortinoRatio?: number; riskFreeRateAnnualPct: number; annualizedReturnPct?: number; downsideDeviationPct?: number; reason: string };
  concentration: { status: string; totalPortfolioValueInr: number; cashWeightPct: number; top5HoldingsPct: number; top10HoldingsPct: number; hhiScore: number; hhiClassification: string; bySector: { key: string; valueInr: number; weightPct: number }[]; byExchange: { key: string; valueInr: number; weightPct: number }[]; note: string };
  exposure: { status: string; equityExposureInr: number; equityExposurePct: number; cryptoExposureInr: number; cryptoExposurePct: number; cashExposureInr: number; cashExposurePct: number; unrealizedLossExposureInr: number; educationalWarnings: { code: string; severity: string; title: string; description: string }[] };
}

interface BetaResponse {
  period: string;
  note: string;
  benchmarks: { symbol: string; displayName: string; exchangeCode: string; status: string; beta?: number; correlation?: number; matchedObservations: number; benchmarkSource: string; benchmarkFreshness: string; reason: string }[];
}

export const RiskAnalyticsPage: React.FC = () => {
  const [period, setPeriod] = useState<typeof PERIODS[number]>('3M');
  const [summary, setSummary] = useState<RiskSummary | null>(null);
  const [beta, setBeta] = useState<BetaResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async (p: string) => {
    setLoading(true);
    setError(null);
    try {
      const [sumRes, betaRes] = await Promise.all([
        apiRequest<RiskSummary>(`/analytics/risk/summary?period=${encodeURIComponent(p)}`),
        apiRequest<BetaResponse>(`/analytics/risk/beta?period=${encodeURIComponent(p)}`),
      ]);
      setSummary(sumRes);
      setBeta(betaRes);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load risk analytics.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(period); }, [load, period]);

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-lg font-semibold">Portfolio Risk Analytics</h1>
          <p className="text-xs text-slate-400">Volatility, drawdown, Sharpe/Sortino, beta, concentration (HHI) &amp; exposure</p>
        </div>
        <div className="flex items-center gap-2">
          <div className="flex gap-1">
            {PERIODS.map((p) => (
              <button
                key={p}
                type="button"
                onClick={() => setPeriod(p)}
                className={`px-2.5 py-1 rounded text-xs font-medium ${period === p ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/40' : 'bg-slate-900 text-slate-400 border border-slate-800'}`}
              >
                {p}
              </button>
            ))}
          </div>
          <button type="button" onClick={() => load(period)} className="inline-flex items-center gap-1 px-2.5 py-1 rounded border border-slate-700 bg-slate-900 text-xs text-slate-300">
            <RotateCw className="w-3.5 h-3.5" aria-hidden="true" /> Refresh
          </button>
        </div>
      </div>

      {error && (
        <div role="alert" className="rounded-lg border border-rose-500/30 bg-rose-500/10 p-3 flex items-center justify-between text-xs text-rose-300">
          <span className="inline-flex items-center gap-2"><AlertCircle className="w-4 h-4" />{error}</span>
          <button type="button" onClick={() => load(period)} className="px-2.5 py-1 rounded bg-rose-500/20 font-medium">Retry</button>
        </div>
      )}

      {loading && !summary && <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-10 text-center text-xs text-slate-400">Loading risk metrics...</div>}

      {summary && (
        <>
          {/* Volatility, Drawdown, Sharpe/Sortino */}
          <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
            <div className="rounded-lg border border-slate-800 bg-slate-900/60 p-4 space-y-1.5">
              <div className="flex items-center justify-between text-xs">
                <span className="font-semibold text-slate-300">Annualized Volatility</span>
                <span className={`px-1.5 py-0.5 rounded text-[10px] font-semibold ${summary.volatility.status === 'OK' ? 'bg-emerald-500/15 text-emerald-300' : 'bg-amber-500/15 text-amber-300'}`}>{summary.volatility.status}</span>
              </div>
              <div className="text-xl font-bold tabular-nums">
                {summary.volatility.annualizedVolatilityPct != null ? formatPct(summary.volatility.annualizedVolatilityPct) : 'Unavailable'}
              </div>
              <p className="text-[10px] text-slate-400">{summary.volatility.reason}</p>
            </div>

            <div className="rounded-lg border border-slate-800 bg-slate-900/60 p-4 space-y-1.5">
              <div className="flex items-center justify-between text-xs">
                <span className="font-semibold text-slate-300">Maximum Drawdown</span>
                <span className={`px-1.5 py-0.5 rounded text-[10px] font-semibold ${summary.drawdown.status === 'OK' ? 'bg-emerald-500/15 text-emerald-300' : 'bg-amber-500/15 text-amber-300'}`}>{summary.drawdown.status}</span>
              </div>
              <div className="text-xl font-bold tabular-nums text-rose-400">
                {summary.drawdown.maxDrawdownPct != null ? formatPct(summary.drawdown.maxDrawdownPct) : 'Unavailable'}
              </div>
              <p className="text-[10px] text-slate-400">{summary.drawdown.reason}</p>
            </div>

            <div className="rounded-lg border border-slate-800 bg-slate-900/60 p-4 space-y-1.5">
              <div className="flex items-center justify-between text-xs">
                <span className="font-semibold text-slate-300">Sharpe / Sortino</span>
                <span className={`px-1.5 py-0.5 rounded text-[10px] font-semibold ${summary.riskAdjusted.sharpeStatus === 'OK' ? 'bg-emerald-500/15 text-emerald-300' : 'bg-amber-500/15 text-amber-300'}`}>{summary.riskAdjusted.sharpeStatus}</span>
              </div>
              <div className="text-xl font-bold tabular-nums">
                {summary.riskAdjusted.sharpeRatio ?? '—'} / {summary.riskAdjusted.sortinoRatio ?? '—'}
              </div>
              <p className="text-[10px] text-slate-400">Risk-free rate: {summary.riskAdjusted.riskFreeRateAnnualPct}% p.a. · {summary.riskAdjusted.reason}</p>
            </div>
          </div>

          {/* Exposure & Concentration */}
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
            <section className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 space-y-3">
              <h2 className="text-sm font-semibold">Portfolio Concentration &amp; HHI</h2>
              <div className="grid grid-cols-3 gap-2 text-xs">
                <div className="rounded border border-slate-800 bg-slate-950/60 p-2.5">
                  <div className="text-[10px] text-slate-400">HHI Score</div>
                  <div className="font-bold tabular-nums">{summary.concentration.hhiScore}</div>
                  <div className="text-[9px] text-amber-300">{summary.concentration.hhiClassification}</div>
                </div>
                <div className="rounded border border-slate-800 bg-slate-950/60 p-2.5">
                  <div className="text-[10px] text-slate-400">Top 5 Holdings</div>
                  <div className="font-bold tabular-nums">{summary.concentration.top5HoldingsPct}%</div>
                </div>
                <div className="rounded border border-slate-800 bg-slate-950/60 p-2.5">
                  <div className="text-[10px] text-slate-400">Cash Weight</div>
                  <div className="font-bold tabular-nums">{summary.concentration.cashWeightPct}%</div>
                </div>
              </div>
              <p className="text-[10px] text-slate-500">{summary.concentration.note}</p>
            </section>

            <section className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 space-y-3">
              <h2 className="text-sm font-semibold">Exposure Breakdown</h2>
              <div className="grid grid-cols-2 gap-2 text-xs">
                <div className="rounded border border-slate-800 bg-slate-950/60 p-2.5">
                  <div className="text-[10px] text-slate-400">Equity</div>
                  <div className="font-bold tabular-nums">{formatINR(summary.exposure.equityExposureInr)} ({summary.exposure.equityExposurePct}%)</div>
                </div>
                <div className="rounded border border-slate-800 bg-slate-950/60 p-2.5">
                  <div className="text-[10px] text-slate-400">Cash</div>
                  <div className="font-bold tabular-nums">{formatINR(summary.exposure.cashExposureInr)} ({summary.exposure.cashExposurePct}%)</div>
                </div>
                <div className="rounded border border-slate-800 bg-slate-950/60 p-2.5">
                  <div className="text-[10px] text-slate-400">Crypto</div>
                  <div className="font-bold tabular-nums">{formatINR(summary.exposure.cryptoExposureInr)} ({summary.exposure.cryptoExposurePct}%)</div>
                </div>
                <div className="rounded border border-slate-800 bg-slate-950/60 p-2.5">
                  <div className="text-[10px] text-slate-400">Unrealized Loss Exp.</div>
                  <div className="font-bold tabular-nums text-rose-400">{formatINR(summary.exposure.unrealizedLossExposureInr)}</div>
                </div>
              </div>
              {summary.exposure.educationalWarnings.map((w) => (
                <div key={w.code} className="rounded border border-amber-500/30 bg-amber-500/10 p-2.5 text-[11px] text-amber-200 flex gap-2">
                  <ShieldAlert className="w-4 h-4 shrink-0 mt-0.5" aria-hidden="true" />
                  <div><strong>{w.title}:</strong> {w.description}</div>
                </div>
              ))}
            </section>
          </div>
        </>
      )}

      {/* Beta & Correlation */}
      {beta && (
        <section className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 space-y-2">
          <h2 className="text-sm font-semibold">Benchmark Beta &amp; Correlation ({beta.period})</h2>
          <div className="overflow-x-auto">
            <table className="w-full text-xs">
              <thead className="bg-slate-950/70 text-slate-400">
                <tr>
                  <th className="text-left px-3 py-2">Benchmark</th>
                  <th className="text-left px-3 py-2">Status</th>
                  <th className="text-right px-3 py-2">Beta</th>
                  <th className="text-right px-3 py-2">Correlation</th>
                  <th className="text-right px-3 py-2">Matched Days</th>
                  <th className="text-center px-3 py-2">Provenance</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/60">
                {beta.benchmarks.map((b) => (
                  <tr key={b.symbol}>
                    <td className="px-3 py-2 font-semibold">{b.symbol} <span className="text-[10px] text-slate-500">{b.exchangeCode}</span></td>
                    <td className="px-3 py-2 text-amber-300">{b.status}</td>
                    <td className="px-3 py-2 text-right tabular-nums">{b.beta ?? '—'}</td>
                    <td className="px-3 py-2 text-right tabular-nums">{b.correlation ?? '—'}</td>
                    <td className="px-3 py-2 text-right tabular-nums">{b.matchedObservations}</td>
                    <td className="px-3 py-2 text-center"><span className={`px-1.5 py-0.5 rounded border text-[9px] font-semibold ${freshnessBadgeClass(b.benchmarkFreshness)}`}>{b.benchmarkSource}</span></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <p className="text-[10px] text-slate-500">{beta.note}</p>
        </section>
      )}
    </div>
  );
};
