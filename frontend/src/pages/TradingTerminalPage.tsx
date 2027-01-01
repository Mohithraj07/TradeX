import React, { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Search, CheckCircle2, AlertCircle } from 'lucide-react';
import { apiRequest } from '../services/api';
import type { CandlePoint, HoldingRecord, InstrumentView, OrderRecord, PortfolioSummary } from '../types';
import { CandlestickChart } from '../components/charts/CandlestickChart';
import { OrderBookPanel } from '../components/execution/OrderBookPanel';
import { OrderFillsModal } from '../components/execution/OrderFillsModal';
import { formatINR, formatPct, formatPrice, freshnessBadgeClass } from '../utils/format';

interface CandlesPayload {
  symbol: string;
  exchangeCode: string;
  source: string;
  candles: CandlePoint[];
  indicators?: {
    sma20?: { time: number; value: number }[];
    ema12?: { time: number; value: number }[];
  };
}

export const TradingTerminalPage: React.FC = () => {
  const [params] = useSearchParams();
  const [instruments, setInstruments] = useState<InstrumentView[]>([]);
  const [filterEx, setFilterEx] = useState<string>('ALL');
  const [search, setSearch] = useState('');
  const [selected, setSelected] = useState<InstrumentView | null>(null);
  const [candleData, setCandleData] = useState<CandlesPayload | null>(null);
  const [showSma, setShowSma] = useState(true);
  const [showEma, setShowEma] = useState(false);

  const [side, setSide] = useState<'BUY' | 'SELL'>('BUY');
  const [orderType, setOrderType] = useState<'MARKET' | 'LIMIT' | 'STOP_LOSS' | 'STOP_LIMIT'>('MARKET');
  const [qty, setQty] = useState('1');
  const [limitPrice, setLimitPrice] = useState('');
  const [triggerPrice, setTriggerPrice] = useState('');
  const [orderMsg, setOrderMsg] = useState<{ type: 'ok' | 'err'; text: string } | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const [summary, setSummary] = useState<PortfolioSummary | null>(null);
  const [orders, setOrders] = useState<OrderRecord[]>([]);
  const [holdings, setHoldings] = useState<HoldingRecord[]>([]);
  const [bottomTab, setBottomTab] = useState<'ORDERS' | 'HOLDINGS'>('ORDERS');
  const [scenario, setScenario] = useState<string>('NORMAL');
  const [depthRefresh, setDepthRefresh] = useState<number>(0);
  const [fillsOrder, setFillsOrder] = useState<OrderRecord | null>(null);

  const refreshAccount = () => {
    apiRequest<PortfolioSummary>('/portfolio').then(setSummary).catch(() => {});
    apiRequest<OrderRecord[]>('/orders').then(setOrders).catch(() => {});
    apiRequest<HoldingRecord[]>('/portfolio/holdings').then(setHoldings).catch(() => {});
    if (selected) {
      apiRequest<InstrumentView[]>('/instruments').then((list) => {
        const tradable = list.filter((i) => !i.isIndex);
        setInstruments(tradable);
        const updated = tradable.find((i) => i.id === selected.id);
        if (updated) setSelected(updated);
      }).catch(() => {});
    }
  };

  useEffect(() => {
    apiRequest<InstrumentView[]>('/instruments').then((list) => {
      const tradable = list.filter((i) => !i.isIndex);
      setInstruments(tradable);
      const qSym = params.get('symbol');
      const qEx = params.get('exchange');
      const found = tradable.find(
        (i) => i.symbol.toUpperCase() === (qSym || 'RELIANCE').toUpperCase()
          && (!qEx || i.exchangeCode.toUpperCase() === qEx.toUpperCase())
      );
      setSelected(found || tradable[0] || null);
    });
    refreshAccount();
  }, [params]);

  useEffect(() => {
    if (!selected) return;
    setLimitPrice(String(Number(selected.lastPrice).toFixed(2)));
    setTriggerPrice(String(Number(selected.lastPrice).toFixed(2)));
    apiRequest<CandlesPayload>(`/market/candles/${selected.symbol}?exchange=${selected.exchangeCode}`)
      .then(setCandleData)
      .catch(() => setCandleData(null));
  }, [selected?.id]);

  const filtered = instruments.filter((i) => {
    const matchEx = filterEx === 'ALL' || i.exchangeCode === filterEx;
    const matchQ = !search || i.symbol.toLowerCase().includes(search.toLowerCase())
      || i.displayName.toLowerCase().includes(search.toLowerCase());
    return matchEx && matchQ;
  });

  const handleOrder = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selected) return;
    setSubmitting(true);
    setOrderMsg(null);
    try {
      const idempotencyKey = typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
        ? crypto.randomUUID()
        : `tx-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
      const res = await apiRequest<OrderRecord>(`/orders?scenario=${encodeURIComponent(scenario)}`, {
        method: 'POST',
        body: JSON.stringify({
          symbol: selected.symbol,
          exchangeCode: selected.exchangeCode,
          side,
          orderType,
          quantity: Number(qty),
          limitPrice: orderType === 'LIMIT' || orderType === 'STOP_LIMIT' ? Number(limitPrice) : null,
          triggerPrice: orderType === 'STOP_LOSS' || orderType === 'STOP_LIMIT' ? Number(triggerPrice) : null,
          validity: 'DAY',
          idempotencyKey,
        }),
      });
      setOrderMsg({ type: 'ok', text: `${res.orderNumber}: ${res.status} (${res.side} ${res.filledQuantity}/${res.quantity} ${res.symbol})` });
      setDepthRefresh((n) => n + 1);
      refreshAccount();
    } catch (err) {
      setOrderMsg({ type: 'err', text: err instanceof Error ? err.message : 'Order failed' });
    } finally {
      setSubmitting(false);
    }
  };

  const handleCancel = async (id: string) => {
    try {
      await apiRequest(`/orders/${id}/cancel`, { method: 'POST' });
      refreshAccount();
    } catch {}
  };

  return (
    <div className="space-y-3">
      <div className="grid grid-cols-1 xl:grid-cols-12 gap-3">
        {/* LEFT: Instrument Watchlist */}
        <div className="xl:col-span-3 rounded-lg border border-slate-800 bg-slate-900/50 flex flex-col max-h-[540px]">
          <div className="p-2.5 border-b border-slate-800 space-y-2">
            <div className="relative">
              <label htmlFor="terminal-symbol-search" className="sr-only">Search instrument symbol</label>
              <Search className="w-3.5 h-3.5 text-slate-500 absolute left-2.5 top-2.5" aria-hidden="true" />
              <input
                id="terminal-symbol-search"
                name="symbolSearch"
                type="search"
                autoComplete="off"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Search symbol..."
                className="w-full rounded bg-slate-950 border border-slate-700 pl-8 pr-2.5 py-1.5 text-xs focus:outline-none focus:border-emerald-500"
              />
            </div>
            <div className="flex gap-1 flex-wrap">
              {['ALL', 'NSE', 'BSE', 'NASDAQ', 'NYSE', 'CRYPTO'].map((ex) => (
                <button
                  key={ex}
                  onClick={() => setFilterEx(ex)}
                  className={`px-2 py-0.5 rounded text-[10px] font-medium ${
                    filterEx === ex ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/40' : 'bg-slate-950 text-slate-400 border border-slate-800'
                  }`}
                >
                  {ex}
                </button>
              ))}
            </div>
          </div>
          <div className="flex-1 overflow-y-auto divide-y divide-slate-800/60">
            {filtered.map((inst) => {
              const active = selected?.id === inst.id;
              const up = Number(inst.changePercent ?? 0) >= 0;
              return (
                <button
                  key={inst.id}
                  onClick={() => setSelected(inst)}
                  className={`w-full text-left px-3 py-2 flex items-center justify-between hover:bg-slate-800/50 transition-colors ${active ? 'bg-slate-800/80 border-l-2 border-emerald-400' : ''}`}
                >
                  <div>
                    <div className="text-xs font-semibold text-slate-100">{inst.symbol}</div>
                    <div className="text-[10px] text-slate-500">{inst.exchangeCode} • {inst.freshness}</div>
                  </div>
                  <div className="text-right">
                    <div className="text-xs tabular-nums text-slate-100">{formatPrice(inst.lastPrice, inst.currency)}</div>
                    <div className={`text-[10px] tabular-nums ${up ? 'text-emerald-400' : 'text-rose-400'}`}>
                      {formatPct(inst.changePercent)}
                    </div>
                  </div>
                </button>
              );
            })}
          </div>
        </div>

        {/* CENTRE: Candlestick Chart */}
        <div className="xl:col-span-6 rounded-lg border border-slate-800 bg-slate-900/50 p-3 flex flex-col">
          {selected && (
            <div className="flex flex-wrap items-center justify-between gap-2 pb-3 mb-2 border-b border-slate-800">
              <div>
                <div className="flex items-center gap-2">
                  <span className="text-sm font-bold text-slate-100">{selected.symbol}</span>
                  <span className="text-[10px] px-1.5 py-0.5 rounded bg-slate-800 text-slate-300">{selected.exchangeCode}</span>
                  <span className={`text-[10px] px-1.5 py-0.5 rounded border ${freshnessBadgeClass(selected.freshness)}`}>
                    {selected.freshness}
                  </span>
                </div>
                <div className="text-[11px] text-slate-400">{selected.displayName}</div>
              </div>
              <div className="flex items-center gap-3">
                <div className="text-right">
                  <div className="text-sm font-bold tabular-nums text-slate-100">{formatPrice(selected.lastPrice, selected.currency)}</div>
                  <div className={`text-[11px] tabular-nums ${Number(selected.changePercent ?? 0) >= 0 ? 'text-emerald-400' : 'text-rose-400'}`}>
                    {formatPct(selected.changePercent)}
                  </div>
                </div>
              </div>
            </div>
          )}

          <div className="flex items-center gap-2 mb-2 text-[11px]">
            <span className="text-slate-500">1D OHLC • Indicators:</span>
            <button onClick={() => setShowSma((v) => !v)}
              className={`px-2 py-0.5 rounded border ${showSma ? 'border-sky-500/50 bg-sky-500/15 text-sky-300' : 'border-slate-700 text-slate-400'}`}>
              SMA 20
            </button>
            <button onClick={() => setShowEma((v) => !v)}
              className={`px-2 py-0.5 rounded border ${showEma ? 'border-amber-500/50 bg-amber-500/15 text-amber-300' : 'border-slate-700 text-slate-400'}`}>
              EMA 12
            </button>
          </div>

          <CandlestickChart
            candles={candleData?.candles || []}
            sma20={candleData?.indicators?.sma20 || []}
            ema12={candleData?.indicators?.ema12 || []}
            showSma={showSma}
            showEma={showEma}
            height={400}
          />
        </div>

        {/* RIGHT: Buy / Sell Order Panel */}
        <div className="xl:col-span-3 rounded-lg border border-slate-800 bg-slate-900/50 p-3 flex flex-col">
          <div className="grid grid-cols-2 gap-1 p-1 rounded-lg bg-slate-950 border border-slate-800 mb-3">
            <button onClick={() => setSide('BUY')}
              className={`py-1.5 rounded text-xs font-bold ${side === 'BUY' ? 'bg-emerald-500 text-slate-950' : 'text-slate-400'}`}>
              BUY
            </button>
            <button onClick={() => setSide('SELL')}
              className={`py-1.5 rounded text-xs font-bold ${side === 'SELL' ? 'bg-rose-500 text-white' : 'text-slate-400'}`}>
              SELL
            </button>
          </div>

          <form onSubmit={handleOrder} className="space-y-3 flex-1">
            <div>
              <label htmlFor="order-type" className="block text-[11px] text-slate-400 mb-1">Order Type</label>
              <select id="order-type" name="orderType" value={orderType} onChange={(e) => setOrderType(e.target.value as never)}
                className="w-full rounded bg-slate-950 border border-slate-700 px-2.5 py-2 text-xs text-slate-100">
                <option value="MARKET">MARKET (Bid/Ask + Slippage)</option>
                <option value="LIMIT">LIMIT</option>
                <option value="STOP_LOSS">STOP_LOSS</option>
                <option value="STOP_LIMIT">STOP_LIMIT</option>
              </select>
            </div>
            <div>
              <label htmlFor="order-qty" className="block text-[11px] text-slate-400 mb-1">Quantity</label>
              <input id="order-qty" name="quantity" type="number" step="any" min="0.0001" required value={qty} onChange={(e) => setQty(e.target.value)}
                className="w-full rounded bg-slate-950 border border-slate-700 px-2.5 py-2 text-xs tabular-nums text-slate-100" />
            </div>
            {(orderType === 'LIMIT' || orderType === 'STOP_LIMIT') && (
              <div>
                <label htmlFor="order-limit-price" className="block text-[11px] text-slate-400 mb-1">Limit Price ({selected?.currency})</label>
                <input id="order-limit-price" name="limitPrice" type="number" step="any" required value={limitPrice} onChange={(e) => setLimitPrice(e.target.value)}
                  className="w-full rounded bg-slate-950 border border-slate-700 px-2.5 py-2 text-xs tabular-nums text-slate-100" />
              </div>
            )}
            {(orderType === 'STOP_LOSS' || orderType === 'STOP_LIMIT') && (
              <div>
                <label htmlFor="order-trigger-price" className="block text-[11px] text-slate-400 mb-1">Trigger Price ({selected?.currency})</label>
                <input id="order-trigger-price" name="triggerPrice" type="number" step="any" required value={triggerPrice} onChange={(e) => setTriggerPrice(e.target.value)}
                  className="w-full rounded bg-slate-950 border border-slate-700 px-2.5 py-2 text-xs tabular-nums text-slate-100" />
              </div>
            )}

            <div className="rounded bg-slate-950 border border-slate-800 p-2.5 text-[11px] space-y-1">
              <div className="flex justify-between text-slate-400">
                <span>Available Cash</span>
                <span className="tabular-nums text-slate-200">{formatINR(summary?.availableCash)}</span>
              </div>
              <div className="flex justify-between text-slate-400">
                <span>Est. Value{selected ? ` (${selected.currency})` : ''}</span>
                <span className="tabular-nums text-slate-200">
                  {selected ? formatPrice((Number(qty) || 0) * Number(orderType === 'LIMIT' ? limitPrice : selected.lastPrice || 0), selected.currency) : '—'}
                </span>
              </div>
            </div>

            {orderMsg && (
              <div className={`p-2 rounded text-[11px] flex items-start gap-1.5 ${
                orderMsg.type === 'ok' ? 'bg-emerald-500/10 border border-emerald-500/30 text-emerald-300' : 'bg-rose-500/10 border border-rose-500/30 text-rose-300'
              }`}>
                {orderMsg.type === 'ok' ? <CheckCircle2 className="w-3.5 h-3.5 shrink-0 mt-0.5" /> : <AlertCircle className="w-3.5 h-3.5 shrink-0 mt-0.5" />}
                <span>{orderMsg.text}</span>
              </div>
            )}

            <button type="submit" disabled={submitting || !selected}
              className={`w-full rounded-lg py-2.5 text-xs font-bold transition-colors disabled:opacity-50 ${
                side === 'BUY' ? 'bg-emerald-500 hover:bg-emerald-400 text-slate-950' : 'bg-rose-500 hover:bg-rose-400 text-white'
              }`}>
              {submitting ? 'Submitting...' : `Place Paper ${side} Order`}
            </button>
            <p className="text-[10px] text-slate-500 text-center">
              Simulated paper execution only • No real funds involved
            </p>
          </form>
        </div>
      </div>

      {/* Phase 2: Simulated L2 Order Book (5 Bid / 5 Ask) */}
      {selected && (
        <OrderBookPanel
          symbol={selected.symbol}
          exchangeCode={selected.exchangeCode}
          currency={selected.currency}
          scenario={scenario}
          onScenarioChange={setScenario}
          onSelectPrice={(p) => {
            setLimitPrice(String(p.toFixed(2)));
            if (orderType === 'MARKET') setOrderType('LIMIT');
          }}
          refreshTrigger={depthRefresh}
        />
      )}

      {/* BOTTOM: Orders & Holdings */}
      <div className="rounded-lg border border-slate-800 bg-slate-900/50">
        <div className="flex items-center gap-4 px-4 border-b border-slate-800 text-xs">
          <button onClick={() => setBottomTab('ORDERS')}
            className={`py-2.5 border-b-2 font-medium ${bottomTab === 'ORDERS' ? 'border-emerald-400 text-emerald-300' : 'border-transparent text-slate-400'}`}>
            Orders ({orders.length})
          </button>
          <button onClick={() => setBottomTab('HOLDINGS')}
            className={`py-2.5 border-b-2 font-medium ${bottomTab === 'HOLDINGS' ? 'border-emerald-400 text-emerald-300' : 'border-transparent text-slate-400'}`}>
            Holdings ({holdings.length})
          </button>
        </div>
        <div className="overflow-x-auto max-h-56">
          {bottomTab === 'ORDERS' ? (
            <table className="w-full text-xs">
              <thead className="text-slate-400 bg-slate-950/60">
                <tr>
                  <th className="text-left px-3 py-2">Order #</th>
                  <th className="text-left px-3 py-2">Symbol</th>
                  <th className="text-left px-3 py-2">Side</th>
                  <th className="text-left px-3 py-2">Type</th>
                  <th className="text-right px-3 py-2">Qty</th>
                  <th className="text-right px-3 py-2">Price</th>
                  <th className="text-left px-3 py-2">Status</th>
                  <th className="text-right px-3 py-2">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/60">
                {orders.map((o) => (
                  <tr key={o.id}>
                    <td className="px-3 py-2 text-slate-400">{o.orderNumber}</td>
                    <td className="px-3 py-2 font-medium">{o.symbol} <span className="text-[10px] text-slate-500">{o.exchangeCode}</span></td>
                    <td className={`px-3 py-2 font-semibold ${o.side === 'BUY' ? 'text-emerald-400' : 'text-rose-400'}`}>{o.side}</td>
                    <td className="px-3 py-2 text-slate-300">{o.orderType}</td>
                    <td className="px-3 py-2 text-right tabular-nums">{o.quantity}</td>
                    <td className="px-3 py-2 text-right tabular-nums">{formatPrice(o.averageFillPrice || o.limitPrice, o.currency)}</td>
                    <td className="px-3 py-2"><span className="px-1.5 py-0.5 rounded bg-slate-800 text-[10px]">{o.status}</span></td>
                    <td className="px-3 py-2 text-right space-x-2">
                      <button
                        type="button"
                        onClick={() => setFillsOrder(o)}
                        className="text-sky-400 hover:underline text-[11px]"
                      >
                        Fills
                      </button>
                      {(o.status === 'OPEN' || o.status === 'TRIGGER_PENDING' || o.status === 'PARTIALLY_FILLED') && (
                        <button type="button" onClick={() => handleCancel(o.id)} className="text-rose-400 hover:underline text-[11px]">Cancel</button>
                      )}
                    </td>
                  </tr>
                ))}
                {orders.length === 0 && <tr><td colSpan={8} className="text-center py-6 text-slate-500">No orders yet. Place your first paper trade above.</td></tr>}
              </tbody>
            </table>
          ) : (
            <table className="w-full text-xs">
              <thead className="text-slate-400 bg-slate-950/60">
                <tr>
                  <th className="text-left px-3 py-2">Symbol</th>
                  <th className="text-right px-3 py-2">Qty</th>
                  <th className="text-right px-3 py-2">Avg Buy</th>
                  <th className="text-right px-3 py-2">LTP</th>
                  <th className="text-right px-3 py-2">Value (INR)</th>
                  <th className="text-right px-3 py-2">Unrealized P&amp;L</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/60">
                {holdings.map((h) => (
                  <tr key={h.id}>
                    <td className="px-3 py-2 font-medium">{h.symbol} <span className="text-[10px] text-slate-500">{h.exchangeCode}</span></td>
                    <td className="px-3 py-2 text-right tabular-nums">{h.quantity}</td>
                    <td className="px-3 py-2 text-right tabular-nums">{formatPrice(h.avgBuyPrice, h.currency)}</td>
                    <td className="px-3 py-2 text-right tabular-nums">{formatPrice(h.lastPrice, h.currency)}</td>
                    <td className="px-3 py-2 text-right tabular-nums">{formatINR(h.currentValueInr)}</td>
                    <td className={`px-3 py-2 text-right tabular-nums font-semibold ${Number(h.unrealizedPnlInr) >= 0 ? 'text-emerald-400' : 'text-rose-400'}`}>
                      {formatINR(h.unrealizedPnlInr)} ({formatPct(h.returnPct)})
                    </td>
                  </tr>
                ))}
                {holdings.length === 0 && <tr><td colSpan={6} className="text-center py-6 text-slate-500">No holdings yet.</td></tr>}
              </tbody>
            </table>
          )}
        </div>
      </div>
      <OrderFillsModal
        orderId={fillsOrder?.id || null}
        currency={fillsOrder?.currency || 'INR'}
        onClose={() => setFillsOrder(null)}
      />
    </div>
  );
};
