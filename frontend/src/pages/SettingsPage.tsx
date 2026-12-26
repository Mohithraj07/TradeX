import React, { useEffect, useState } from 'react';
import { Trash2 } from 'lucide-react';
import { apiRequest } from '../services/api';

interface ProfileBundle {
  personal?: { fullName?: string; country?: string; stateRegion?: string; preferredLanguage?: string };
  trading?: { experienceLevel?: string; defaultExchange?: string; preferredBenchmark?: string };
  financial?: { monthlyIncomeRange?: string; monthlySavingsRange?: string; riskTolerance?: string; investmentHorizon?: string } | null;
  onboarding?: { completed?: boolean; financialProfileSkipped?: boolean } | null;
}

export const SettingsPage: React.FC = () => {
  const [newCapital, setNewCapital] = useState('5000000');
  const [confirmed, setConfirmed] = useState(false);
  const [msg, setMsg] = useState('');
  const [profile, setProfile] = useState<ProfileBundle | null>(null);
  const [profileMsg, setProfileMsg] = useState('');

  const loadProfile = () => {
    apiRequest<ProfileBundle>('/profile').then(setProfile).catch(() => {});
  };

  useEffect(() => { loadProfile(); }, []);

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

  const handleDeleteFinancial = async () => {
    setProfileMsg('');
    await apiRequest('/profile/financial', { method: 'DELETE' });
    setProfileMsg('Optional financial profile deleted.');
    loadProfile();
  };

  return (
    <div className="space-y-4 max-w-2xl">
      <div>
        <h1 className="text-lg font-semibold">Account Settings</h1>
        <p className="text-xs text-slate-400">Manage your optional profile and virtual paper trading capital (audit logs are never deleted)</p>
      </div>

      {/* Onboarding & Optional Financial Profile Summary */}
      <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 space-y-2.5 text-xs">
        <div className="flex items-center justify-between">
          <h2 className="text-sm font-semibold text-slate-100">Profile &amp; Preferences</h2>
          <span className="px-2 py-0.5 rounded bg-slate-800 text-[10px] text-slate-300">
            Onboarding: {profile?.onboarding?.completed ? 'Completed' : 'Optional'}
          </span>
        </div>
        <div className="text-slate-300 space-y-1">
          <div>Country: <strong>{profile?.personal?.country || 'IN'}</strong> • Language: <strong>{profile?.personal?.preferredLanguage || 'en'}</strong></div>
          <div>Experience: <strong>{profile?.trading?.experienceLevel || 'BEGINNER'}</strong> • Default Exchange: <strong>{profile?.trading?.defaultExchange || 'NSE'}</strong></div>
        </div>
        <div className="pt-2 border-t border-slate-800 flex items-center justify-between gap-2">
          <div className="text-slate-400">
            Optional Financial Profile:{' '}
            <strong className="text-slate-200">{profile?.financial ? 'Saved (range-only)' : 'Skipped / Not provided'}</strong>
          </div>
          {profile?.financial && (
            <button type="button" onClick={handleDeleteFinancial}
              className="inline-flex items-center gap-1 px-2.5 py-1 rounded border border-rose-500/30 bg-rose-500/10 text-rose-300 text-[11px]">
              <Trash2 className="w-3.5 h-3.5" aria-hidden="true" /> Delete Financial Profile
            </button>
          )}
        </div>
        {profileMsg && <p className="text-xs text-emerald-400">{profileMsg}</p>}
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
