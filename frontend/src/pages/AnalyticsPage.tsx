import React, { useCallback, useEffect, useState } from 'react';
import { AlertCircle, Camera, RotateCw, Info } from 'lucide-react';
import { apiRequest } from '../services/api';
import { formatINR, formatPct, freshnessBadgeClass } from '../utils/format';
import { PortfolioHistoryChart } from '../components/analytics/PortfolioHistoryChart';
import type {
  AllocationBucket,
  AllocationResponse,
  AttributionItem,
  AttributionResponse,
  BenchmarkComparisonResponse,
  PortfolioHistoryResponse,
  PortfolioReturnsResponse,
  PortfolioSummaryAnalytics,
} from '../types';

interface TradingStats {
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

const PERIODS = ['1W', '1M', '3M', '6M', '1Y', 'ALL'] as const;
const BAR_COLORS = ['bg-emerald-500', 'bg-sky-500', 'bg-indigo-500', 'bg-amber-500', 'bg-rose-500', 'bg-cyan-500', 'bg-violet-500'];

export const AnalyticsPage: React.FC = () => {
  const [summary, setSummary] = useState<PortfolioSummaryAnalytics | null>(null);
  const [history, setHistory] = useState<PortfolioHistoryResponse | null>(null);
  const [returns, setReturns] = useState<PortfolioReturnsResponse | null>(null);
  const [allocation, setAllocation] = useState<AllocationResponse | null>(null);
  const [attribution, setAttribution] = useState<AttributionResponse | null>(null);
  const [benchmarks, setBenchmarks] = useState<BenchmarkComparisonResponse | null>(null);
  const [tradingStats, setTradingStats] = useState<TradingStats | null>(null);

  const [period, setPeriod] = useState<typeof PERIODS[number]>('3M');
  const [allocTab, setAllocTab] = useState<'ASSET' | 'SECTOR' | 'EXCHANGE' | 'INSTRUMENT'>('ASSET');
  const [attrTab, setAttrTab] = useState<'INSTRUMENT' | 'SECTOR' | 'EXCHANGE' | 'ASSET'>('INSTRUMENT');

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [capturing, setCapturing] = useState(false);
  const [snapshotMsg, setSnapshotMsg] = useState<string | null>(null);

  const skipInitialBenchFetch = React.useRef(true);

  const loadAll = useCallback(async (selectedPeriod: string) => {
    setLoading(true);
    setError(null);
    try {
      const [sumRes, histRes, retRes, allocRes, attrRes, benchRes, perfRes] = await Promise.all([
        apiRequest<PortfolioSummaryAnalytics>('/analytics/portfolio/summary'),
        apiRequest<PortfolioHistoryResponse>('/analytics/portfolio/history?limit=365'),
        apiRequest<PortfolioReturnsResponse>('/analytics/portfolio/returns'),
        apiRequest<AllocationResponse>('/analytics/portfolio/allocation'),
        apiRequest<AttributionResponse>('/analytics/portfolio/attribution'),
        apiRequest<BenchmarkComparisonResponse>(`/analytics/portfolio/benchmarks?period=${encodeURIComponent(selectedPeriod)}`),
        apiRequest<TradingStats>('/analytics/performance'),
      ]);
      setSummary(sumRes);
      setHistory(histRes);
      setReturns(retRes);
      setAllocation(allocRes);
      setAttribution(attrRes);
      setBenchmarks(benchRes);
      setTradingStats(perfRes);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load portfolio analytics.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadAll('3M');
  }, [loadAll]);

  useEffect(() => {
    if (skipInitialBenchFetch.current) {
      skipInitialBenchFetch.current = false;
      return;
    }
    apiRequest<BenchmarkComparisonResponse>(`/analytics/portfolio/benchmarks?period=${encodeURIComponent(period)}`)
      .then(setBenchmarks)
      .catch((err) => setError(err instanceof Error ? err.message : 'Unable to load benchmark comparison.'));
  }, [period]);

  const handleCaptureSnapshot = async () => {
    setCapturing(true);
    setSnapshotMsg(null);
    try {
      const res = await apiRequest<{ snapshotDate: string; created: boolean }>('/analytics/portfolio/snapshots/capture', {
        method: 'POST',
      });
      setSnapshotMsg(`Snapshot ${res.created ? 'captured' : 'updated'} for ${res.snapshotDate} (Asia/Kolkata).`);
      await loadAll(period);
    } catch (err) {
      setSnapshotMsg(err instanceof Error ? err.message : 'Snapshot capture failed.');
    } finally {
      setCapturing(false);
    }
  };

  const activeAllocBuckets: AllocationBucket[] = allocation
    ? allocTab === 'ASSET'
      ? allocation.byAssetClass
      : allocTab === 'SECTOR'
        ? allocation.bySector
        : allocTab === 'EXCHANGE'
          ? allocation.byExchange
          : allocation.byInstrument
    : [];

  const activeAttrItems: AttributionItem[] = attribution
    ? attrTab === 'INSTRUMENT'
      ? attribution.byInstrument
      : attrTab === 'SECTOR'
        ? attribution.bySector
        : attrTab === 'EXCHANGE'
          ? attribution.byExchange
          : attribution.byAssetClass
    : [];

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-lg font-semibold">Advanced Portfolio &amp; Trading Analytics</h1>
          <p className="text-xs text-slate-400">
            TWR, XIRR, allocation, attribution, benchmarks &amp; daily valuation snapshots (INR reporting currency)
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={handleCaptureSnapshot}
            disabled={capturing}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-emerald-500/20 hover:bg-emerald-500/30 border border-emerald-500/40 text-xs font-medium text-emerald-300 disabled:opacity-50"
          >
            <Camera className="w-3.5 h-3.5" aria-hidden="true" />
            {capturing ? 'Capturing...' : 'Capture Snapshot'}
          </button>
          <button
            type="button"
            onClick={() => loadAll(period)}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-900 hover:bg-slate-800 border border-slate-700 text-xs text-slate-300"
          >
            <RotateCw className="w-3.5 h-3.5" aria-hidden="true" /> Refresh
          </button>
        </div>
      </div>

      {snapshotMsg && (
        <div className="rounded-lg border border-emerald-500/30 bg-emerald-500/10 px-3 py-2 text-xs text-emerald-300">
          {snapshotMsg}
        </div>
      )}

      {error && (
        <div role="alert" className="rounded-lg border border-rose-500/30 bg-rose-500/10 p-3 flex items-center justify-between gap-3 text-xs text-rose-300">
          <span className="inline-flex items-center gap-2"><AlertCircle className="w-4 h-4" />{error}</span>
          <button type="button" onClick={() => loadAll(period)} className="px-2.5 py-1 rounded bg-rose-500/20 hover:bg-rose-500/30 font-medium">
            Retry
          </button>
        </div>
      )}

      {loading && !summary && (
        <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-10 text-center text-xs text-slate-400">
          Loading portfolio analytics...
        </div>
      )}

      {/* A. Portfolio Overview */}
      {summary && (
        <section className="space-y-2" aria-label="Portfolio overview">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-xs font-semibold uppercase tracking-wider text-slate-400">Portfolio Valuation ({summary.accountNumber})</h2>
            <div className="flex items-center gap-2 text-[10px]">
              <span className={`px-2 py-0.5 rounded border font-semibold ${freshnessBadgeClass(summary.freshness)}`}>
                {summary.freshness}
              </span>
              <span className="px-2 py-0.5 rounded bg-slate-800 text-slate-300">{summary.valuationSource}</span>
              <span className="text-slate-500">{summary.snapshotCount} snapshot(s)</span>
            </div>
          </div>
          <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
            {[
              ['Total Equity', formatINR(summary.totalEquityInr), 'text-slate-100'],
              ['Holdings Market Value', formatINR(summary.holdingsMarketValueInr), 'text-slate-100'],
              ['Invested Cost Basis', formatINR(summary.investedCostBasisInr), 'text-slate-100'],
              ['Available Cash', formatINR(summary.availableCashInr), 'text-slate-100'],
              ['Total P&L', formatINR(summary.totalPnlInr), summary.totalPnlInr >= 0 ? 'text-emerald-400' : 'text-rose-400'],
              ['Realized P&L', formatINR(summary.realizedPnlInr), summary.realizedPnlInr >= 0 ? 'text-emerald-400' : 'text-rose-400'],
              ['Unrealized P&L', formatINR(summary.unrealizedPnlInr), summary.unrealizedPnlInr >= 0 ? 'text-emerald-400' : 'text-rose-400'],
              ['Total Return', formatPct(summary.totalReturnPct), summary.totalReturnPct >= 0 ? 'text-emerald-400' : 'text-rose-400'],
            ].map(([label, val, cls]) => (
              <div key={label} className="rounded-lg border border-slate-800 bg-slate-900/60 p-3.5">
                <div className="text-[11px] text-slate-400">{label}</div>
                <div className={`text-base font-bold tabular-nums mt-1 ${cls}`}>{val}</div>
              </div>
            ))}
          </div>
        </section>
      )}

      {/* B. Historical Performance Chart */}
      <section className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 space-y-3" aria-label="Historical performance">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="text-sm font-semibold">Portfolio Valuation History</h2>
            <p className="text-[11px] text-slate-400">Daily snapshots (Asia/Kolkata). Historical values are never fabricated.</p>
          </div>
          <div className="flex gap-1">
            {PERIODS.map((p) => (
              <button
                key={p}
                type="button"
                onClick={() => setPeriod(p)}
                className={`px-2.5 py-1 rounded text-xs font-medium ${period === p ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/40' : 'bg-slate-950 text-slate-400 border border-slate-800'}`}
              >
                {p}
              </button>
            ))}
          </div>
        </div>
        {history && history.points.length >= 2 ? (
          <PortfolioHistoryChart points={history.points} height={260} />
        ) : (
          <div className="rounded-lg border border-dashed border-slate-700 bg-slate-950/40 p-6 text-center text-xs text-slate-400 space-y-1">
            <div className="font-semibold text-amber-300">INSUFFICIENT_DATA</div>
            <p>{history?.note || 'At least two daily snapshots are required to render a valuation curve.'}</p>
          </div>
        )}
      </section>

      {/* C. Return Analytics (TWR / XIRR) */}
      {returns && (
        <section className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 space-y-3" aria-label="Return analytics">
          <h2 className="text-sm font-semibold">Time-Weighted &amp; Money-Weighted Returns</h2>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
            <div className="rounded-lg border border-slate-800 bg-slate-950/60 p-3.5 space-y-1.5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold text-slate-300">Cumulative TWR</span>
                <span className={`px-1.5 py-0.5 rounded text-[10px] font-semibold ${returns.twrStatus === 'OK' ? 'bg-emerald-500/15 text-emerald-300' : 'bg-amber-500/15 text-amber-300'}`}>
                  {returns.twrStatus}
                </span>
              </div>
              <div className="text-xl font-bold tabular-nums">
                {returns.twrStatus === 'OK' && returns.cumulativeTwrPct != null ? formatPct(returns.cumulativeTwrPct) : 'Unavailable'}
              </div>
              {returns.annualizedTwrPct != null && (
                <div className="text-[11px] text-slate-400">Annualized: {formatPct(returns.annualizedTwrPct)}</div>
              )}
              <p className="text-[10px] text-slate-500">{returns.twrMethodology}</p>
            </div>

            <div className="rounded-lg border border-slate-800 bg-slate-950/60 p-3.5 space-y-1.5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold text-slate-300">XIRR (Money-Weighted Return)</span>
                <span className={`px-1.5 py-0.5 rounded text-[10px] font-semibold ${returns.xirrStatus === 'OK' ? 'bg-emerald-500/15 text-emerald-300' : 'bg-amber-500/15 text-amber-300'}`}>
                  {returns.xirrStatus}
                </span>
              </div>
              <div className="text-xl font-bold tabular-nums">
                {returns.xirrStatus === 'OK' && returns.xirrPct != null ? formatPct(returns.xirrPct) : 'Unavailable'}
              </div>
              <div className="text-[11px] text-slate-400">External cashflows detected: {returns.externalCashflowCount}</div>
              <p className="text-[10px] text-slate-500">{returns.xirrMethodology}</p>
            </div>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-xs">
              <thead className="bg-slate-950/70 text-slate-400">
                <tr>
                  <th className="text-left px-3 py-2">Period</th>
                  <th className="text-left px-3 py-2">Status</th>
                  <th className="text-right px-3 py-2">Simple Return</th>
                  <th className="text-right px-3 py-2">TWR</th>
                  <th className="text-left px-3 py-2">Note</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/60">
                {returns.periodReturns.map((pr) => (
                  <tr key={pr.period}>
                    <td className="px-3 py-2 font-semibold">{pr.period}</td>
                    <td className="px-3 py-2">
                      <span className={pr.status === 'OK' ? 'text-emerald-400' : 'text-amber-300'}>{pr.status}</span>
                    </td>
                    <td className="px-3 py-2 text-right tabular-nums">{pr.simpleReturnPct != null ? formatPct(pr.simpleReturnPct) : '—'}</td>
                    <td className="px-3 py-2 text-right tabular-nums">{pr.twrPct != null ? formatPct(pr.twrPct) : '—'}</td>
                    <td className="px-3 py-2 text-[11px] text-slate-400">{pr.reason || '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {/* D. Allocation Dashboard */}
      {allocation && (
        <section className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 space-y-3" aria-label="Allocation dashboard">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h2 className="text-sm font-semibold">Portfolio Allocation</h2>
              <p className="text-[11px] text-slate-400">Total value: {formatINR(allocation.totalPortfolioValueInr)} · Asset-class sum: {allocation.reconciledPctSum}%</p>
            </div>
            <div className="flex gap-1 text-xs">
              {([['ASSET', 'Asset Class'], ['SECTOR', 'Sector'], ['EXCHANGE', 'Exchange'], ['INSTRUMENT', 'Instrument']] as const).map(([k, lbl]) => (
                <button
                  key={k}
                  type="button"
                  onClick={() => setAllocTab(k)}
                  className={`px-2.5 py-1 rounded ${allocTab === k ? 'bg-sky-500/20 text-sky-300 border border-sky-500/40' : 'bg-slate-950 text-slate-400 border border-slate-800'}`}
                >
                  {lbl}
                </button>
              ))}
            </div>
          </div>

          {activeAllocBuckets.length === 0 ? (
            <div className="py-6 text-center text-xs text-slate-500">No holdings in this allocation category.</div>
          ) : (
            <div className="space-y-2.5">
              {activeAllocBuckets.map((b, idx) => (
                <div key={b.key} className="space-y-1 text-xs">
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-medium text-slate-200">{b.label}</span>
                    <span className="tabular-nums text-slate-300">
                      {formatINR(b.marketValueInr)} · <strong>{b.allocationPct}%</strong>
                    </span>
                  </div>
                  <div className="h-2 rounded-full bg-slate-800 overflow-hidden">
                    <div
                      className={`h-full rounded-full ${BAR_COLORS[idx % BAR_COLORS.length]}`}
                      style={{ width: `${Math.max(1, Math.min(100, Number(b.allocationPct)))}%` }}
                    />
                  </div>
                </div>
              ))}
            </div>
          )}
          <p className="text-[10px] text-slate-500">{allocation.note}</p>
        </section>
      )}

      {/* E. Performance Attribution */}
      {attribution && (
        <section className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 space-y-3" aria-label="Performance attribution">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h2 className="text-sm font-semibold">Performance Attribution</h2>
              <p className="text-[11px] text-slate-400">
                Portfolio P&amp;L: {formatINR(attribution.portfolioTotalPnlInr)} · Attributed: {formatINR(attribution.attributedPnlTotalInr)} · Reconciliation diff: {formatINR(attribution.reconciliationDiffInr)}
              </p>
            </div>
            <div className="flex gap-1 text-xs">
              {([['INSTRUMENT', 'Instrument'], ['SECTOR', 'Sector'], ['EXCHANGE', 'Exchange'], ['ASSET', 'Asset Class']] as const).map(([k, lbl]) => (
                <button
                  key={k}
                  type="button"
                  onClick={() => setAttrTab(k)}
                  className={`px-2.5 py-1 rounded ${attrTab === k ? 'bg-indigo-500/20 text-indigo-300 border border-indigo-500/40' : 'bg-slate-950 text-slate-400 border border-slate-800'}`}
                >
                  {lbl}
                </button>
              ))}
            </div>
          </div>

          {activeAttrItems.length === 0 ? (
            <div className="py-6 text-center text-xs text-slate-500">No holdings available to attribute P&amp;L.</div>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-xs">
                <thead className="bg-slate-950/70 text-slate-400">
                  <tr>
                    <th className="text-left px-3 py-2">Item</th>
                    <th className="text-right px-3 py-2">Market Value</th>
                    <th className="text-right px-3 py-2">Holding Return</th>
                    <th className="text-right px-3 py-2">Total P&amp;L</th>
                    <th className="text-right px-3 py-2">Portfolio Contrib %</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800/60">
                  {activeAttrItems.map((it) => (
                    <tr key={it.key}>
                      <td className="px-3 py-2 font-medium text-slate-200">{it.label}</td>
                      <td className="px-3 py-2 text-right tabular-nums">{formatINR(it.marketValueInr)}</td>
                      <td className={`px-3 py-2 text-right tabular-nums ${it.holdingReturnPct >= 0 ? 'text-emerald-400' : 'text-rose-400'}`}>
                        {formatPct(it.holdingReturnPct)}
                      </td>
                      <td className={`px-3 py-2 text-right tabular-nums font-semibold ${it.totalPnlInr >= 0 ? 'text-emerald-400' : 'text-rose-400'}`}>
                        {formatINR(it.totalPnlInr)}
                      </td>
                      <td className={`px-3 py-2 text-right tabular-nums ${it.portfolioContributionPct >= 0 ? 'text-emerald-400' : 'text-rose-400'}`}>
                        {formatPct(it.portfolioContributionPct)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          <p className="text-[10px] text-slate-500">{attribution.reconciliationNote}</p>
        </section>
      )}

      {/* F. Benchmark Comparison */}
      {benchmarks && (
        <section className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 space-y-3" aria-label="Benchmark comparison">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-sm font-semibold">Benchmark Comparison ({benchmarks.period})</h2>
            <span className="text-[11px] text-slate-400">
              Portfolio: {benchmarks.portfolioStatus === 'OK' && benchmarks.portfolioReturnPct != null ? formatPct(benchmarks.portfolioReturnPct) : benchmarks.portfolioStatus}
            </span>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-2.5">
            {benchmarks.benchmarks.map((b) => (
              <div key={b.symbol} className="rounded-lg border border-slate-800 bg-slate-950/60 p-3 text-xs space-y-1">
                <div className="flex items-center justify-between gap-1">
                  <span className="font-semibold text-slate-100">{b.symbol}</span>
                  <span className={`px-1.5 py-0.5 rounded border text-[9px] font-semibold ${freshnessBadgeClass(b.freshness)}`}>
                    {b.freshness}
                  </span>
                </div>
                <div className="text-[10px] text-slate-400 truncate">{b.displayName}</div>
                <div className={`text-sm font-bold tabular-nums ${Number(b.periodReturnPct ?? 0) >= 0 ? 'text-emerald-400' : 'text-rose-400'}`}>
                  {b.status === 'OK' && b.periodReturnPct != null ? formatPct(b.periodReturnPct) : b.status}
                </div>
                <div className="text-[9px] text-slate-500">{b.source}</div>
              </div>
            ))}
          </div>
          <p className="text-[10px] text-slate-500">{benchmarks.note}</p>
        </section>
      )}

      {/* Existing Trading Analytics KPI Grid (preserved) */}
      <section className="space-y-2" aria-label="Trading statistics">
        <h2 className="text-xs font-semibold uppercase tracking-wider text-slate-400">Trading Execution Statistics</h2>
        <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
          {[
            ['Total Trades', tradingStats?.totalTrades ?? 0],
            ['Win Rate', `${tradingStats?.winRatePct ?? 0}%`],
            ['Profit Factor', tradingStats?.profitFactor ?? 0],
            ['Total Charges', formatINR(tradingStats?.totalChargesInr)],
            ['Winning Trades', tradingStats?.winningTrades ?? 0],
            ['Losing Trades', tradingStats?.losingTrades ?? 0],
            ['Gross Profit', formatINR(tradingStats?.grossProfitInr)],
            ['Gross Loss', formatINR(tradingStats?.grossLossInr)],
          ].map(([label, val]) => (
            <div key={String(label)} className="rounded-lg border border-slate-800 bg-slate-900/60 p-3.5">
              <div className="text-[11px] text-slate-400">{label}</div>
              <div className="text-base font-bold tabular-nums mt-1">{val}</div>
            </div>
          ))}
        </div>
      </section>

      {summary && (
        <div className="rounded-lg border border-slate-800 bg-slate-900/40 p-3 flex items-start gap-2 text-[11px] text-slate-400">
          <Info className="w-4 h-4 shrink-0 mt-0.5 text-sky-400" aria-hidden="true" />
          <span>{summary.disclaimer}</span>
        </div>
      )}
    </div>
  );
};
