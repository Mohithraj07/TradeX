import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ShieldCheck, AlertCircle } from 'lucide-react';
import { apiRequest } from '../services/api';
import { useAuthStore } from '../store/useAuthStore';
import type { UserSummary } from '../types';

interface AuthPayload {
  accessToken: string;
  refreshToken: string;
  user: UserSummary;
}

export const RegisterPage: React.FC = () => {
  const [fullName, setFullName] = useState('');
  const [username, setUsername] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [initialCapital, setInitialCapital] = useState('5000000');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const setAuth = useAuthStore((s) => s.setAuth);
  const navigate = useNavigate();

  const onSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const data = await apiRequest<AuthPayload>('/auth/register', {
        method: 'POST',
        body: JSON.stringify({
          fullName,
          username,
          email,
          password,
          initialCapital: Number(initialCapital) || 5000000,
        }),
      });
      setAuth(data.accessToken, data.refreshToken, data.user);
      navigate('/');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Registration failed');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-slate-950 p-4">
      <div className="w-full max-w-md rounded-xl border border-slate-800 bg-slate-900/70 p-6 shadow-2xl">
        <div className="flex items-center gap-3 mb-5">
          <div className="h-10 w-10 rounded-lg bg-emerald-500/20 border border-emerald-500/40 flex items-center justify-center font-bold text-emerald-400">
            TX
          </div>
          <div>
            <h1 className="text-xl font-bold tracking-tight text-slate-100">Create TradeX Account</h1>
            <p className="text-xs text-amber-400 flex items-center gap-1 mt-0.5">
              <ShieldCheck className="w-3.5 h-3.5" /> Free Virtual Capital • Zero Real Money
            </p>
          </div>
        </div>

        {error && (
          <div className="mb-4 p-3 rounded-lg bg-rose-500/10 border border-rose-500/30 text-rose-300 text-xs flex items-center gap-2">
            <AlertCircle className="w-4 h-4 shrink-0" /> {error}
          </div>
        )}

        <form onSubmit={onSubmit} className="space-y-3.5">
          <div>
            <label htmlFor="reg-fullname" className="block text-xs text-slate-400 mb-1">Full Name</label>
            <input id="reg-fullname" name="fullName" type="text" autoComplete="name" required value={fullName} onChange={(e) => setFullName(e.target.value)}
              className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-sm text-slate-100 focus:outline-none focus:border-emerald-500" />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label htmlFor="reg-username" className="block text-xs text-slate-400 mb-1">Username</label>
              <input id="reg-username" name="username" type="text" autoComplete="username" required minLength={3} value={username} onChange={(e) => setUsername(e.target.value)}
                className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-sm text-slate-100 focus:outline-none focus:border-emerald-500" />
            </div>
            <div>
              <label htmlFor="reg-capital" className="block text-xs text-slate-400 mb-1">Starting Capital (INR)</label>
              <input id="reg-capital" name="initialCapital" type="number" min={10000} step={10000} value={initialCapital} onChange={(e) => setInitialCapital(e.target.value)}
                className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-sm text-slate-100 tabular-nums focus:outline-none focus:border-emerald-500" />
            </div>
          </div>
          <div>
            <label htmlFor="reg-email" className="block text-xs text-slate-400 mb-1">Email</label>
            <input id="reg-email" name="email" type="email" autoComplete="email" required value={email} onChange={(e) => setEmail(e.target.value)}
              className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-sm text-slate-100 focus:outline-none focus:border-emerald-500" />
          </div>
          <div>
            <label htmlFor="reg-password" className="block text-xs text-slate-400 mb-1">Password (min 8 chars)</label>
            <input id="reg-password" name="password" type="password" autoComplete="new-password" required minLength={8} value={password} onChange={(e) => setPassword(e.target.value)}
              className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-sm text-slate-100 focus:outline-none focus:border-emerald-500" />
          </div>
          <button type="submit" disabled={loading}
            className="w-full rounded-lg bg-emerald-500 hover:bg-emerald-400 text-slate-950 font-semibold py-2.5 text-sm transition-colors disabled:opacity-60">
            {loading ? 'Creating account...' : 'Create Paper Trading Account'}
          </button>
        </form>

        <p className="mt-4 text-center text-xs text-slate-400">
          Already have an account?{' '}
          <Link to="/login" className="text-emerald-400 hover:underline font-medium">Sign in</Link>
        </p>
      </div>
    </div>
  );
};
