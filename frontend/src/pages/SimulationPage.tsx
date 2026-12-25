import React, { useState } from 'react';
import { Play, StepForward } from 'lucide-react';
import { apiRequest } from '../services/api';
import { CandlestickChart } from '../components/charts/CandlestickChart';
import type { CandlePoint } from '../types';
import { formatINR } from '../utils/format';

interface SimView {
  id: string;
  symbol: string;
  exchangeCode: string;
  cashBalance: number;
  positionQty: number;
  avgEntryPrice: number;
  currentPrice: number;
  totalEquity: number;
  realizedPnl: number;
  barIndex: number;
  totalBars: number;
  visibleCandles: CandlePoint[];
}

export const SimulationPage: React.FC = () => {
  const [symbol, setSymbol] = useState('RELIANCE');
  const [exchangeCode, setExchangeCode] = useState('NSE');
  const [session, setSession] = useState<SimView | null>(null);
  const [qty, setQty] = useState('10');
  const [err, setErr] = useState('');

  const start = async () => {
    setErr('');
    try {
      const s = await apiRequest<SimView>('/simulation/sessions', {
        method: 'POST',
        body: JSON.stringify({ symbol, exchangeCode, startingCapital: 1000000 }),
      });
      setSession(s);
    } catch (e) {
      setErr(e instanceof Error ? e.message : 'Failed to start replay');
    }
  };

  const step = async (delta = 1) => {
    if (!session) return;
    const s = await apiRequest<SimView>(`/simulation/sessions/${session.id}/step`, {
      method: 'POST',
      body: JSON.stringify({ delta }),
    });
    setSession(s);
  };

  const trade = async (side: 'BUY' | 'SELL') => {
    if (!session) return;
    setErr('');
    try {
      const s = await apiRequest<SimView>(`/simulation/sessions/${session.id}/orders`, {
        method: 'POST',
        body: JSON.stringify({ side, quantity: Number(qty) }),
      });
      setSession(s);
    } catch (e) {
      setErr(e instanceof Error ? e.message : 'Order failed');
    }
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-lg font-semibold">Historical Trading Replay Simulator</h1>
          <p className="text-xs text-slate-400">Bar-by-bar replay strictly prevents look-ahead bias • Clearly labeled HISTORICAL_REPLAY</p>
        </div>
        <div className="flex gap-2">
          <input id="sim-symbol" name="symbol" aria-label="Replay symbol" value={symbol} onChange={(e) => setSymbol(e.target.value.toUpperCase())} className="w-28 rounded bg-slate-900 border border-slate-700 px-2.5 py-1.5 text-xs" />
          <select id="sim-exchange" name="exchangeCode" aria-label="Replay exchange" value={exchangeCode} onChange={(e) => setExchangeCode(e.target.value)} className="rounded bg-slate-900 border border-slate-700 px-2 py-1.5 text-xs">
            <option value="NSE">NSE</option><option value="NASDAQ">NASDAQ</option><option value="CRYPTO">CRYPTO</option>
          </select>
          <button onClick={start} className="inline-flex items-center gap-1 px-3 py-1.5 rounded bg-emerald-500 text-slate-950 font-semibold text-xs">
            <Play className="w-3.5 h-3.5" /> Start Replay
          </button>
        </div>
      </div>

      {err && <div className="text-xs text-rose-400 bg-rose-500/10 border border-rose-500/30 rounded p-2">{err}</div>}

      {session ? (
        <div className="space-y-3">
          <div className="grid grid-cols-2 md:grid-cols-5 gap-2.5 text-xs">
            <div className="p-3 rounded border border-slate-800 bg-slate-900/60"><div className="text-slate-400">Bar Progress</div><div className="font-bold tabular-nums mt-0.5">{session.barIndex + 1} / {session.totalBars}</div></div>
            <div className="p-3 rounded border border-slate-800 bg-slate-900/60"><div className="text-slate-400">Bar Close</div><div className="font-bold tabular-nums mt-0.5">{Number(session.currentPrice).toFixed(2)}</div></div>
            <div className="p-3 rounded border border-slate-800 bg-slate-900/60"><div className="text-slate-400">Replay Cash</div><div className="font-bold tabular-nums mt-0.5">{formatINR(session.cashBalance)}</div></div>
            <div className="p-3 rounded border border-slate-800 bg-slate-900/60"><div className="text-slate-400">Position Qty</div><div className="font-bold tabular-nums mt-0.5">{session.positionQty}</div></div>
            <div className="p-3 rounded border border-slate-800 bg-slate-900/60"><div className="text-slate-400">Total Equity</div><div className="font-bold tabular-nums mt-0.5 text-emerald-400">{formatINR(session.totalEquity)}</div></div>
          </div>

          <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-3">
            <CandlestickChart candles={session.visibleCandles} height={360} />
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button onClick={() => step(1)} className="inline-flex items-center gap-1 px-3 py-2 rounded bg-sky-500/20 border border-sky-500/40 text-sky-300 text-xs font-semibold">
              <StepForward className="w-3.5 h-3.5" /> Next Bar (+1)
            </button>
            <button onClick={() => step(5)} className="px-3 py-2 rounded bg-slate-800 text-xs">+5 Bars</button>
            <input id="sim-qty" name="quantity" aria-label="Replay order quantity" type="number" min="1" value={qty} onChange={(e) => setQty(e.target.value)} className="w-20 rounded bg-slate-900 border border-slate-700 px-2.5 py-2 text-xs tabular-nums" />
            <button onClick={() => trade('BUY')} className="px-4 py-2 rounded bg-emerald-500 text-slate-950 font-bold text-xs">BUY @ Close</button>
            <button onClick={() => trade('SELL')} className="px-4 py-2 rounded bg-rose-500 text-white font-bold text-xs">SELL @ Close</button>
          </div>
        </div>
      ) : (
        <div className="rounded-lg border border-dashed border-slate-700 p-10 text-center text-xs text-slate-500">
          Choose an instrument and click <strong>Start Replay</strong> to practice trading historical bars without look-ahead bias.
        </div>
      )}
    </div>
  );
};
