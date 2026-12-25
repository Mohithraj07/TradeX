import React, { useState } from 'react';
import { apiRequest } from '../services/api';

export const SettingsPage: React.FC = () => {
  const [newCapital, setNewCapital] = useState('5000000');
  const [confirmed, setConfirmed] = useState(false);
  const [msg, setMsg] = useState('');

  const handleReset = async (e: React.FormEvent) => {
    e.preventDefault();
    setMsg('');
    try {
      await apiRequest('/account/reset', {
        method: 'POST',
        body: JSON.stringify({
          newCapital: Number(newCapital),
          confirmed,
          reason: 'User-initiated reset from Settings',
        }),
      });
      setMsg('Paper trading account reset successfully. Audit ledger preserved.');
      setConfirmed(false);
    } catch (err) {
      setMsg(err instanceof Error ? err.message : 'Reset failed');
    }
  };

  return (
    <div className="space-y-4 max-w-2xl">
      <div>
        <h1 className="text-lg font-semibold">Account Settings</h1>
        <p className="text-xs text-slate-400">Manage your virtual paper trading capital (audit logs are never deleted)</p>
      </div>
      <form onSubmit={handleReset} className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 space-y-3">
        <h2 className="text-sm font-semibold text-slate-100">Reset Paper Account Capital</h2>
        <div>
          <label htmlFor="reset-capital" className="block text-xs text-slate-400 mb-1">New Initial Capital (INR)</label>
          <input id="reset-capital" name="newCapital" type="number" min="10000" step="10000" value={newCapital} onChange={(e) => setNewCapital(e.target.value)}
            className="w-full rounded bg-slate-950 border border-slate-700 px-3 py-2 text-xs tabular-nums" />
        </div>
        <label htmlFor="reset-confirm" className="flex items-center gap-2 text-xs text-slate-300">
          <input id="reset-confirm" name="confirmed" type="checkbox" checked={confirmed} onChange={(e) => setConfirmed(e.target.checked)} />
          I explicitly confirm resetting my virtual paper trading balance.
        </label>
        <button type="submit" className="px-4 py-2 rounded bg-amber-500 text-slate-950 font-semibold text-xs">
          Reset Paper Balance
        </button>
        {msg && <p className="text-xs text-emerald-300 pt-1">{msg}</p>}
      </form>
    </div>
  );
};
