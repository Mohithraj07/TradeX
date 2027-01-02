import React, { useEffect, useState } from 'react';
import { Plus, Trash2, ArrowUp, ArrowDown, Bell } from 'lucide-react';
import { Link } from 'react-router-dom';
import { apiRequest } from '../services/api';
import { formatPct, formatPrice, freshnessBadgeClass } from '../utils/format';

interface WatchlistItemView {
  id: string;
  symbol: string;
  displayName: string;
  exchangeCode: string;
  currency: string;
  lastPrice: number;
  changePercent: number;
  freshness: string;
  activeAlertCount: number;
}

interface WatchlistView {
  id: string;
  name: string;
  description?: string;
  items: WatchlistItemView[];
  intelligence?: {
    avgChangePercent?: number;
    bestPerformer?: { symbol: string; exchangeCode: string; changePercent: number };
    worstPerformer?: { symbol: string; exchangeCode: string; changePercent: number };
  };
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

  const removeItem = async (watchlistId: string, itemId: string) => {
    await apiRequest(`/watchlists/${watchlistId}/items/${itemId}`, { method: 'DELETE' });
    load();
  };

  const moveItem = async (w: WatchlistView, index: number, direction: -1 | 1) => {
    const target = index + direction;
    if (target < 0 || target >= w.items.length) return;
    const ids = w.items.map((it) => it.id);
    [ids[index], ids[target]] = [ids[target], ids[index]];
    await apiRequest(`/watchlists/${w.id}/items/reorder`, {
      method: 'POST',
      body: JSON.stringify({ itemIds: ids }),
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
          <h1 className="text-lg font-semibold">Custom Watchlists &amp; Intelligence</h1>
          <p className="text-xs text-slate-400">Private watchlists with deterministic reordering, provenance badges, and alert counts</p>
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
              <div>
                <h2 className="text-sm font-semibold text-slate-100">{w.name}</h2>
                {w.intelligence?.avgChangePercent != null && (
                  <div className="text-[10px] text-slate-400">
                    Avg change: <span className={Number(w.intelligence.avgChangePercent) >= 0 ? 'text-emerald-400' : 'text-rose-400'}>{formatPct(w.intelligence.avgChangePercent)}</span>
                    {w.intelligence.bestPerformer && ` · Best: ${w.intelligence.bestPerformer.symbol} (${formatPct(w.intelligence.bestPerformer.changePercent)})`}
                  </div>
                )}
              </div>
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
              {w.items.map((it, idx) => (
                <div key={it.id} className="flex items-center justify-between py-2 gap-2 text-xs">
                  <div className="flex items-center gap-2 min-w-0">
                    <div className="flex flex-col">
                      <button type="button" onClick={() => moveItem(w, idx, -1)} disabled={idx === 0} aria-label={`Move ${it.symbol} up`} className="text-slate-500 hover:text-slate-200 disabled:opacity-30"><ArrowUp className="w-3 h-3" /></button>
                      <button type="button" onClick={() => moveItem(w, idx, 1)} disabled={idx === w.items.length - 1} aria-label={`Move ${it.symbol} down`} className="text-slate-500 hover:text-slate-200 disabled:opacity-30"><ArrowDown className="w-3 h-3" /></button>
                    </div>
                    <Link to={`/markets/${it.exchangeCode}/${it.symbol}`} className="truncate hover:underline">
                      <strong className="text-slate-200">{it.symbol}</strong> <span className="text-[10px] text-slate-500">{it.exchangeCode}</span>
                    </Link>
                    <span className={`px-1 py-0.5 rounded border text-[9px] font-semibold ${freshnessBadgeClass(it.freshness)}`}>{it.freshness}</span>
                    {it.activeAlertCount > 0 && (
                      <span className="inline-flex items-center gap-0.5 text-[9px] text-amber-300"><Bell className="w-2.5 h-2.5" />{it.activeAlertCount}</span>
                    )}
                  </div>
                  <div className="flex items-center gap-2 shrink-0">
                    <span className="tabular-nums">{formatPrice(it.lastPrice, it.currency)} <span className={Number(it.changePercent) >= 0 ? 'text-emerald-400' : 'text-rose-400'}>{formatPct(it.changePercent)}</span></span>
                    <button type="button" onClick={() => removeItem(w.id, it.id)} aria-label={`Remove ${it.symbol}`} className="text-rose-400/80 hover:text-rose-300"><Trash2 className="w-3 h-3" /></button>
                  </div>
                </div>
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
