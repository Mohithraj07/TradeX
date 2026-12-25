import React, { useEffect, useState } from 'react';
import { Plus, Trash2 } from 'lucide-react';
import { Link } from 'react-router-dom';
import { apiRequest } from '../services/api';
import { formatPct, formatPrice } from '../utils/format';

interface WatchlistView {
  id: string;
  name: string;
  description?: string;
  items: { id: string; symbol: string; displayName: string; exchangeCode: string; currency: string; lastPrice: number; changePercent: number }[];
}

export const WatchlistsPage: React.FC = () => {
  const [lists, setLists] = useState<WatchlistView[]>([]);
  const [name, setName] = useState('');
  const [symbol, setSymbol] = useState('RELIANCE');
  const [exchange, setExchange] = useState('NSE');

  const load = () => apiRequest<WatchlistView[]>('/watchlists').then(setLists).catch(() => {});
  useEffect(() => { load(); }, []);

  const create = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return;
    await apiRequest('/watchlists', { method: 'POST', body: JSON.stringify({ name }) });
    setName('');
    load();
  };

  const addItem = async (watchlistId: string) => {
    await apiRequest(`/watchlists/${watchlistId}/items`, {
      method: 'POST',
      body: JSON.stringify({ symbol, exchangeCode: exchange }),
    });
    load();
  };

  const removeList = async (id: string) => {
    await apiRequest(`/watchlists/${id}`, { method: 'DELETE' });
    load();
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-lg font-semibold">Custom Watchlists</h1>
          <p className="text-xs text-slate-400">Private watchlists isolated to your TradeX account</p>
        </div>
        <form onSubmit={create} className="flex gap-2">
          <label htmlFor="watchlist-new-name" className="sr-only">New watchlist name</label>
          <input id="watchlist-new-name" name="watchlistName" value={name} onChange={(e) => setName(e.target.value)} placeholder="New watchlist name..."
            className="rounded-lg bg-slate-900 border border-slate-700 px-3 py-1.5 text-xs" />
          <button type="submit" className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-emerald-500 text-slate-950 font-semibold text-xs">
            <Plus className="w-3.5 h-3.5" aria-hidden="true" /> Create
          </button>
        </form>
      </div>

      <div className="grid md:grid-cols-2 gap-4">
        {lists.map((w) => (
          <div key={w.id} className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 space-y-3">
            <div className="flex items-center justify-between">
              <h2 className="text-sm font-semibold text-slate-100">{w.name}</h2>
              <button onClick={() => removeList(w.id)} aria-label={`Delete watchlist ${w.name}`} className="text-rose-400 hover:text-rose-300"><Trash2 className="w-4 h-4" aria-hidden="true" /></button>
            </div>
            <div className="flex gap-2">
              <label htmlFor={`wl-sym-${w.id}`} className="sr-only">Symbol to add to {w.name}</label>
              <input id={`wl-sym-${w.id}`} name="symbol" value={symbol} onChange={(e) => setSymbol(e.target.value.toUpperCase())} placeholder="Symbol"
                className="flex-1 rounded bg-slate-950 border border-slate-700 px-2.5 py-1 text-xs" />
              <label htmlFor={`wl-ex-${w.id}`} className="sr-only">Exchange for {w.name}</label>
              <select id={`wl-ex-${w.id}`} name="exchangeCode" value={exchange} onChange={(e) => setExchange(e.target.value)}
                className="rounded bg-slate-950 border border-slate-700 px-2 py-1 text-xs">
                <option value="NSE">NSE</option>
                <option value="BSE">BSE</option>
                <option value="NASDAQ">NASDAQ</option>
                <option value="NYSE">NYSE</option>
                <option value="CRYPTO">CRYPTO</option>
              </select>
              <button onClick={() => addItem(w.id)} className="px-2.5 py-1 rounded bg-slate-800 hover:bg-slate-700 text-xs">Add</button>
            </div>
            <div className="divide-y divide-slate-800/70">
              {w.items.map((it) => (
                <Link key={it.id} to={`/trading?symbol=${it.symbol}&exchange=${it.exchangeCode}`}
                  className="flex items-center justify-between py-2 hover:bg-slate-800/40 px-1 rounded text-xs">
                  <span><strong className="text-slate-200">{it.symbol}</strong> <span className="text-[10px] text-slate-500">{it.exchangeCode}</span></span>
                  <span className="tabular-nums">{formatPrice(it.lastPrice, it.currency)} <span className={Number(it.changePercent) >= 0 ? 'text-emerald-400' : 'text-rose-400'}>{formatPct(it.changePercent)}</span></span>
                </Link>
              ))}
              {w.items.length === 0 && <div className="text-xs text-slate-500 py-3">No instruments added yet.</div>}
            </div>
          </div>
        ))}
        {lists.length === 0 && (
          <div className="md:col-span-2 rounded-lg border border-dashed border-slate-700 p-8 text-center text-xs text-slate-500">
            Create your first custom watchlist above (e.g. "Indian Blue Chips" or "US Tech").
          </div>
        )}
      </div>
    </div>
  );
};
