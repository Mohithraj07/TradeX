import React, { useEffect, useState } from 'react';
import { apiRequest } from '../services/api';
import type { OrderRecord } from '../types';
import { OrderFillsModal } from '../components/execution/OrderFillsModal';
import { formatINR, formatPrice } from '../utils/format';

export const OrdersPage: React.FC = () => {
  const [orders, setOrders] = useState<OrderRecord[]>([]);
  const [selectedOrder, setSelectedOrder] = useState<OrderRecord | null>(null);
  const load = () => apiRequest<OrderRecord[]>('/orders').then(setOrders).catch(() => {});
  useEffect(() => { load(); }, []);

  const cancel = async (id: string) => {
    await apiRequest(`/orders/${id}/cancel`, { method: 'POST' });
    load();
  };

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-lg font-semibold">Orders &amp; Execution History</h1>
        <p className="text-xs text-slate-400">
          Complete audit trail of your virtual paper trading orders (SIMULATED_DEPTH execution engine)
        </p>
      </div>
      <div className="rounded-lg border border-slate-800 bg-slate-900/50 overflow-x-auto">
        <table className="w-full text-xs">
          <thead className="bg-slate-950/70 text-slate-400">
            <tr>
              <th className="text-left px-3 py-2.5">Order #</th>
              <th className="text-left px-3 py-2.5">Symbol</th>
              <th className="text-left px-3 py-2.5">Side</th>
              <th className="text-left px-3 py-2.5">Type</th>
              <th className="text-right px-3 py-2.5">Filled / Qty</th>
              <th className="text-right px-3 py-2.5">Avg Fill / Limit</th>
              <th className="text-right px-3 py-2.5">Est/Act Charges</th>
              <th className="text-left px-3 py-2.5">Status</th>
              <th className="text-right px-3 py-2.5">Action</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-800/70">
            {orders.map((o) => {
              const filled = Number(o.filledQuantity || 0);
              const qty = Number(o.quantity || 1);
              const pct = Math.min(100, Math.round((filled / qty) * 100));
              return (
                <tr key={o.id} className="hover:bg-slate-800/30">
                  <td className="px-3 py-2.5 text-slate-400">{o.orderNumber}</td>
                  <td className="px-3 py-2.5 font-semibold">{o.symbol} <span className="text-[10px] text-slate-500">{o.exchangeCode}</span></td>
                  <td className={`px-3 py-2.5 font-semibold ${o.side === 'BUY' ? 'text-emerald-400' : 'text-rose-400'}`}>{o.side}</td>
                  <td className="px-3 py-2.5 text-slate-300">{o.orderType}</td>
                  <td className="px-3 py-2.5 text-right tabular-nums">
                    <div>{filled} / {o.quantity}</div>
                    <div className="w-16 h-1 ml-auto mt-1 rounded bg-slate-800 overflow-hidden">
                      <div className="h-full bg-emerald-500" style={{ width: `${pct}%` }} />
                    </div>
                  </td>
                  <td className="px-3 py-2.5 text-right tabular-nums">{formatPrice(o.averageFillPrice || o.limitPrice, o.currency)}</td>
                  <td className="px-3 py-2.5 text-right tabular-nums text-slate-300">{formatINR(o.actualCharges || o.estimatedCharges)}</td>
                  <td className="px-3 py-2.5"><span className="px-2 py-0.5 rounded bg-slate-800 text-[10px]">{o.status}</span></td>
                  <td className="px-3 py-2.5 text-right space-x-2">
                    <button
                      type="button"
                      onClick={() => setSelectedOrder(o)}
                      className="text-sky-400 hover:underline"
                    >
                      Fills
                    </button>
                    {(o.status === 'OPEN' || o.status === 'TRIGGER_PENDING' || o.status === 'PARTIALLY_FILLED') && (
                      <button type="button" onClick={() => cancel(o.id)} className="text-rose-400 hover:underline">Cancel</button>
                    )}
                  </td>
                </tr>
              );
            })}
            {orders.length === 0 && <tr><td colSpan={9} className="text-center py-8 text-slate-500">No orders placed yet.</td></tr>}
          </tbody>
        </table>
      </div>
      <OrderFillsModal
        orderId={selectedOrder?.id || null}
        currency={selectedOrder?.currency || 'INR'}
        onClose={() => setSelectedOrder(null)}
      />
    </div>
  );
};
