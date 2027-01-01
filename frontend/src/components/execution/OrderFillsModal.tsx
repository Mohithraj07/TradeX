import React, { useCallback, useEffect, useState } from 'react';
import { X, AlertCircle, RotateCw } from 'lucide-react';
import { apiRequest } from '../../services/api';
import type { OrderExecutionSummary, OrderFillRecord } from '../../types';
import { formatINR, formatPrice } from '../../utils/format';

interface OrderFillsModalProps {
  orderId: string | null;
  currency: string;
  onClose: () => void;
}

export const OrderFillsModal: React.FC<OrderFillsModalProps> = ({ orderId, currency, onClose }) => {
  const [summary, setSummary] = useState<OrderExecutionSummary | null>(null);
  const [fills, setFills] = useState<OrderFillRecord[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadFills = useCallback(() => {
    if (!orderId) return;
    setLoading(true);
    setError(null);
    setSummary(null);
    setFills([]);
    Promise.all([
      apiRequest<OrderExecutionSummary>(`/orders/${orderId}/execution-summary`),
      apiRequest<OrderFillRecord[]>(`/orders/${orderId}/fills`),
    ])
      .then(([s, f]) => {
        setSummary(s);
        setFills(f);
      })
      .catch((err) => {
        setError(err instanceof Error ? err.message : 'Unable to load execution details.');
      })
      .finally(() => {
        setLoading(false);
      });
  }, [orderId]);

  useEffect(() => {
    loadFills();
  }, [loadFills]);

  if (!orderId) return null;

  const pct = summary ? Math.min(100, Math.max(0, Number(summary.fillPct))) : 0;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4"
      role="dialog"
      aria-modal="true"
      aria-label="Order execution fills"
    >
      <div className="w-full max-w-3xl rounded-xl border border-slate-800 bg-slate-900 p-4 space-y-4 max-h-[85vh] overflow-y-auto">
        <div className="flex items-center justify-between">
          <div>
            <h2 className="text-sm font-semibold">
              Execution Details {summary ? `— ${summary.orderNumber}` : ''}
            </h2>
            {summary && (
              <p className="text-[11px] text-slate-400">
                {summary.side} {summary.symbol} ({summary.exchangeCode}) · {summary.orderType} · Source:{' '}
                <span className="text-amber-300 font-medium">{summary.source}</span>
              </p>
            )}
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close execution details"
            className="p-1 rounded hover:bg-slate-800 text-slate-400"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {loading && <div className="py-6 text-center text-xs text-slate-400">Loading fill history...</div>}

        {!loading && error && (
          <div
            role="alert"
            className="rounded-lg border border-rose-500/30 bg-rose-500/10 p-4 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3 text-xs text-rose-300"
          >
            <div className="flex items-start gap-2">
              <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" />
              <span>{error}</span>
            </div>
            <button
              type="button"
              onClick={loadFills}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded bg-rose-500/20 hover:bg-rose-500/30 text-rose-200 font-medium"
            >
              <RotateCw className="w-3.5 h-3.5" />
              Retry
            </button>
          </div>
        )}

        {summary && !loading && !error && (
          <>
            <div className="space-y-1.5">
              <div className="flex justify-between text-[11px]">
                <span className="text-slate-400">
                  Fill Progress: <strong className="text-slate-200">{summary.filledQuantity} / {summary.orderedQuantity}</strong> ({pct.toFixed(1)}%)
                </span>
                <span className="px-1.5 py-0.5 rounded bg-slate-800 text-[10px] font-medium">{summary.status}</span>
              </div>
              <div className="h-2 rounded-full bg-slate-800 overflow-hidden">
                <div className="h-full bg-emerald-500 transition-all" style={{ width: `${pct}%` }} />
              </div>
              {summary.rejectionReason && (
                <p className="text-[11px] text-amber-300">{summary.rejectionReason}</p>
              )}
            </div>

            <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 text-[11px]">
              <div className="rounded-lg bg-slate-950/60 border border-slate-800 p-2.5">
                <div className="text-slate-400 text-[10px]">Avg Fill Price</div>
                <div className="font-semibold tabular-nums">
                  {summary.averageFillPrice ? formatPrice(summary.averageFillPrice, currency) : '—'}
                </div>
              </div>
              <div className="rounded-lg bg-slate-950/60 border border-slate-800 p-2.5">
                <div className="text-slate-400 text-[10px]">Remaining Qty</div>
                <div className="font-semibold tabular-nums">{summary.remainingQuantity}</div>
              </div>
              <div className="rounded-lg bg-slate-950/60 border border-slate-800 p-2.5">
                <div className="text-slate-400 text-[10px]">Wtd Slippage / Impact</div>
                <div className="font-semibold tabular-nums">
                  {Number(summary.weightedSlippageBps).toFixed(2)} / {Number(summary.weightedImpactBps).toFixed(2)} bps
                </div>
              </div>
              <div className="rounded-lg bg-slate-950/60 border border-slate-800 p-2.5">
                <div className="text-slate-400 text-[10px]">Total Charges</div>
                <div className="font-semibold tabular-nums">{formatINR(summary.totalChargesInr)}</div>
              </div>
            </div>

            <div className="rounded-lg border border-slate-800 overflow-x-auto">
              <table className="w-full text-[11px]">
                <thead className="bg-slate-950/70 text-slate-400">
                  <tr>
                    <th className="text-left px-2.5 py-2">#</th>
                    <th className="text-right px-2.5 py-2">Qty</th>
                    <th className="text-right px-2.5 py-2">Ref Price</th>
                    <th className="text-right px-2.5 py-2">Exec Price</th>
                    <th className="text-left px-2.5 py-2">Flag</th>
                    <th className="text-right px-2.5 py-2">Spread</th>
                    <th className="text-right px-2.5 py-2">Impact</th>
                    <th className="text-right px-2.5 py-2">Slippage</th>
                    <th className="text-right px-2.5 py-2">Charges</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800/60">
                  {fills.map((f) => (
                    <tr key={f.fillId}>
                      <td className="px-2.5 py-1.5 text-slate-400">{f.fillSeq}</td>
                      <td className="px-2.5 py-1.5 text-right tabular-nums">{f.quantity}</td>
                      <td className="px-2.5 py-1.5 text-right tabular-nums">{formatPrice(f.referencePrice, currency)}</td>
                      <td className="px-2.5 py-1.5 text-right tabular-nums font-medium">{formatPrice(f.executionPrice, currency)}</td>
                      <td className="px-2.5 py-1.5">{f.liquidityFlag}</td>
                      <td className="px-2.5 py-1.5 text-right tabular-nums">{Number(f.spreadBps).toFixed(2)}</td>
                      <td className="px-2.5 py-1.5 text-right tabular-nums">{Number(f.marketImpactBps).toFixed(2)}</td>
                      <td className="px-2.5 py-1.5 text-right tabular-nums">{Number(f.slippageBps).toFixed(2)}</td>
                      <td className="px-2.5 py-1.5 text-right tabular-nums">{formatINR(f.chargesInr)}</td>
                    </tr>
                  ))}
                  {fills.length === 0 && (
                    <tr>
                      <td colSpan={9} className="text-center py-6 text-slate-500">No fills recorded for this order.</td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </>
        )}
      </div>
    </div>
  );
};
