import React, { useEffect, useState } from 'react';
import { Bell, Plus, Trash2, AlertCircle } from 'lucide-react';
import { apiRequest } from '../services/api';

interface AlertRecord {
  id: string;
  symbol: string;
  exchangeCode: string;
  alertType: string;
  thresholdValue: number;
  triggerMode: string;
  enabled: boolean;
  triggerCount: number;
  lastTriggeredAt?: string;
  lastObservedPrice?: number;
  lastDataSource?: string;
  notes?: string;
}

interface AlertEventRecord {
  id: string;
  symbol: string;
  exchangeCode: string;
  alertType: string;
  observedValue: number;
  thresholdValue: number;
  dataSource: string;
  dataFreshness: string;
  message: string;
  triggeredAt: string;
}

export const AlertsPage: React.FC = () => {
  const [alerts, setAlerts] = useState<AlertRecord[]>([]);
  const [history, setHistory] = useState<AlertEventRecord[]>([]);
  const [symbol, setSymbol] = useState('RELIANCE');
  const [exchangeCode, setExchangeCode] = useState('NSE');
  const [alertType, setAlertType] = useState('PRICE_ABOVE');
  const [thresholdValue, setThresholdValue] = useState('1600');
  const [triggerMode, setTriggerMode] = useState('ONCE');
  const [error, setError] = useState<string | null>(null);

  const load = async () => {
    try {
      const [a, h] = await Promise.all([
        apiRequest<AlertRecord[]>('/alerts'),
        apiRequest<{ content: AlertEventRecord[] }>('/alerts/history?page=0&size=20'),
      ]);
      setAlerts(a);
      setHistory(h.content || []);
      setError(null);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load alerts.');
    }
  };

  useEffect(() => { load(); }, []);

  const createAlert = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    try {
      await apiRequest('/alerts', {
        method: 'POST',
        body: JSON.stringify({
          symbol,
          exchangeCode,
          alertType,
          thresholdValue: Number(thresholdValue),
          triggerMode,
        }),
      });
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create alert.');
    }
  };

  const toggleAlert = async (a: AlertRecord) => {
    await apiRequest(`/alerts/${a.id}`, {
      method: 'PATCH',
      body: JSON.stringify({ enabled: !a.enabled }),
    });
    load();
  };

  const deleteAlert = async (id: string) => {
    await apiRequest(`/alerts/${id}`, { method: 'DELETE' });
    load();
  };

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-lg font-semibold flex items-center gap-2"><Bell className="w-4 h-4 text-emerald-400" /> Price Alerts</h1>
        <p className="text-xs text-slate-400">PostgreSQL-deduplicated alerts evaluated on configured interval with transparent data provenance</p>
      </div>

      {error && (
        <div role="alert" className="rounded-lg border border-rose-500/30 bg-rose-500/10 p-3 flex items-center gap-2 text-xs text-rose-300">
          <AlertCircle className="w-4 h-4" />{error}
        </div>
      )}

      <form onSubmit={createAlert} className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 grid grid-cols-2 md:grid-cols-6 gap-2.5 text-xs items-end">
        <div>
          <label htmlFor="alert-symbol" className="block text-[10px] text-slate-400 mb-1">Symbol</label>
          <input id="alert-symbol" value={symbol} onChange={(e) => setSymbol(e.target.value.toUpperCase())} className="w-full rounded bg-slate-950 border border-slate-700 px-2.5 py-1.5" />
        </div>
        <div>
          <label htmlFor="alert-exchange" className="block text-[10px] text-slate-400 mb-1">Exchange</label>
          <select id="alert-exchange" value={exchangeCode} onChange={(e) => setExchangeCode(e.target.value)} className="w-full rounded bg-slate-950 border border-slate-700 px-2 py-1.5">
            {['NSE', 'BSE', 'NASDAQ', 'NYSE', 'CRYPTO'].map((ex) => <option key={ex} value={ex}>{ex}</option>)}
          </select>
        </div>
        <div>
          <label htmlFor="alert-type" className="block text-[10px] text-slate-400 mb-1">Condition</label>
          <select id="alert-type" value={alertType} onChange={(e) => setAlertType(e.target.value)} className="w-full rounded bg-slate-950 border border-slate-700 px-2 py-1.5">
            <option value="PRICE_ABOVE">Price Above</option>
            <option value="PRICE_BELOW">Price Below</option>
            <option value="PERCENT_CHANGE_ABOVE">% Change Above</option>
            <option value="PERCENT_CHANGE_BELOW">% Change Below</option>
          </select>
        </div>
        <div>
          <label htmlFor="alert-threshold" className="block text-[10px] text-slate-400 mb-1">Threshold</label>
          <input id="alert-threshold" type="number" step="0.01" value={thresholdValue} onChange={(e) => setThresholdValue(e.target.value)} className="w-full rounded bg-slate-950 border border-slate-700 px-2.5 py-1.5" />
        </div>
        <div>
          <label htmlFor="alert-mode" className="block text-[10px] text-slate-400 mb-1">Trigger Mode</label>
          <select id="alert-mode" value={triggerMode} onChange={(e) => setTriggerMode(e.target.value)} className="w-full rounded bg-slate-950 border border-slate-700 px-2 py-1.5">
            <option value="ONCE">Once</option>
            <option value="REPEAT_ON_RESET">Repeat on Reset</option>
          </select>
        </div>
        <button type="submit" className="inline-flex items-center justify-center gap-1 px-3 py-1.5 rounded bg-emerald-500 text-slate-950 font-semibold">
          <Plus className="w-3.5 h-3.5" /> Create Alert
        </button>
      </form>

      <div className="rounded-lg border border-slate-800 bg-slate-900/50 overflow-x-auto">
        <table className="w-full text-xs">
          <thead className="bg-slate-950/70 text-slate-400">
            <tr>
              <th className="text-left px-3 py-2">Instrument</th>
              <th className="text-left px-3 py-2">Condition</th>
              <th className="text-right px-3 py-2">Threshold</th>
              <th className="text-center px-3 py-2">Mode</th>
              <th className="text-center px-3 py-2">Status</th>
              <th className="text-right px-3 py-2">Triggers</th>
              <th className="text-right px-3 py-2">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-800/60">
            {alerts.map((a) => (
              <tr key={a.id}>
                <td className="px-3 py-2 font-semibold">{a.symbol} <span className="text-[10px] text-slate-500">{a.exchangeCode}</span></td>
                <td className="px-3 py-2">{a.alertType.replace(/_/g, ' ')}</td>
                <td className="px-3 py-2 text-right tabular-nums">{a.thresholdValue}</td>
                <td className="px-3 py-2 text-center text-[10px]">{a.triggerMode}</td>
                <td className="px-3 py-2 text-center">
                  <span className={`px-1.5 py-0.5 rounded text-[10px] font-semibold ${a.enabled ? 'bg-emerald-500/15 text-emerald-300' : 'bg-slate-800 text-slate-400'}`}>
                    {a.enabled ? 'ACTIVE' : 'PAUSED'}
                  </span>
                </td>
                <td className="px-3 py-2 text-right tabular-nums">{a.triggerCount}</td>
                <td className="px-3 py-2 text-right space-x-2">
                  <button type="button" onClick={() => toggleAlert(a)} className="text-sky-400 hover:underline">{a.enabled ? 'Pause' : 'Enable'}</button>
                  <button type="button" onClick={() => deleteAlert(a.id)} aria-label={`Delete alert ${a.symbol}`} className="text-rose-400 hover:text-rose-300"><Trash2 className="w-3.5 h-3.5 inline" /></button>
                </td>
              </tr>
            ))}
            {alerts.length === 0 && <tr><td colSpan={7} className="px-3 py-6 text-center text-slate-500">No alerts created yet.</td></tr>}
          </tbody>
        </table>
      </div>

      <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 space-y-2">
        <h2 className="text-sm font-semibold">Trigger History</h2>
        {history.length === 0 ? (
          <p className="text-xs text-slate-500">No alert trigger events recorded yet.</p>
        ) : (
          <div className="divide-y divide-slate-800/60 text-xs">
            {history.map((ev) => (
              <div key={ev.id} className="py-2 flex flex-wrap justify-between gap-2">
                <span className="text-slate-200">{ev.message}</span>
                <span className="text-[10px] text-slate-500">{new Date(ev.triggeredAt).toLocaleString()}</span>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};
