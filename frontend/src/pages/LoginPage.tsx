import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ShieldCheck, AlertCircle, Eye, EyeOff, Info } from 'lucide-react';
import { apiRequest } from '../services/api';
import { useAuthStore } from '../store/useAuthStore';
import type { UserSummary } from '../types';

interface AuthPayload {
  accessToken: string;
  refreshToken: string;
  user: UserSummary;
}

export const LoginPage: React.FC = () => {
  const [emailOrUsername, setEmailOrUsername] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [showForgot, setShowForgot] = useState(false);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const setAuth = useAuthStore((s) => s.setAuth);
  const navigate = useNavigate();

  const onSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const data = await apiRequest<AuthPayload>('/auth/login', {
        method: 'POST',
        body: JSON.stringify({ emailOrUsername: emailOrUsername.trim(), password }),
      });
      setAuth(data.accessToken, data.refreshToken, data.user);
      navigate('/');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Login failed');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-slate-950 p-4">
      <div className="w-full max-w-4xl grid md:grid-cols-2 rounded-2xl border border-slate-800 bg-slate-900/70 overflow-hidden shadow-2xl">
        {/* Left Branding Panel (purely decorative illustration — NO fake live prices) */}
        <div className="hidden md:flex flex-col justify-between p-8 bg-slate-950 border-r border-slate-800">
          <div className="flex items-center gap-3">
            <div className="h-10 w-10 rounded-lg bg-emerald-500/20 border border-emerald-500/40 flex items-center justify-center font-bold text-emerald-400">
              TX
            </div>
            <div>
              <div className="text-base font-bold text-slate-100 tracking-tight">TradeX</div>
              <div className="text-[11px] text-amber-400 flex items-center gap-1">
                <ShieldCheck className="w-3.5 h-3.5" /> Paper Trading &amp; Learning
              </div>
            </div>
          </div>

          <div className="space-y-4">
            <h2 className="text-2xl font-bold text-slate-100 leading-snug">
              Practice markets safely with virtual capital.
            </h2>
            <p className="text-xs text-slate-400 leading-relaxed">
              Multi-market simulator covering NSE, BSE, NASDAQ, NYSE, and Crypto spot with double-entry ledger accounting, technical charts, replay simulation, and risk tools.
            </p>
            <svg viewBox="0 0 320 96" className="w-full h-24 rounded-lg bg-slate-900/60 border border-slate-800 p-2" aria-hidden="true">
              <polyline fill="none" stroke="#10b981" strokeWidth="2.5" points="8,72 48,60 88,66 128,44 168,50 208,28 248,36 288,18 312,24" />
              <line x1="8" y1="80" x2="312" y2="80" stroke="#334155" strokeDasharray="3 3" />
            </svg>
          </div>

          <p className="text-[11px] text-slate-500">
            Educational simulator only • Zero real money or broker execution
          </p>
        </div>

        {/* Right Login Form */}
        <div className="p-6 sm:p-8 flex flex-col justify-center">
          <div className="flex items-center gap-3 mb-6 md:hidden">
            <div className="h-9 w-9 rounded-lg bg-emerald-500/20 border border-emerald-500/40 flex items-center justify-center font-bold text-emerald-400">
              TX
            </div>
            <div>
              <h1 className="text-lg font-bold tracking-tight text-slate-100">TradeX</h1>
              <p className="text-[11px] text-amber-400">Paper Trading Platform</p>
            </div>
          </div>

          <h1 className="text-xl font-bold tracking-tight text-slate-100 hidden md:block">Sign in to TradeX</h1>
          <p className="text-xs text-slate-400 mt-1 mb-5 hidden md:block">Access your virtual paper trading account and learning progress.</p>

          {error && (
            <div role="alert" className="mb-4 p-3 rounded-lg bg-rose-500/10 border border-rose-500/30 text-rose-300 text-xs flex items-center gap-2">
              <AlertCircle className="w-4 h-4 shrink-0" /> {error}
            </div>
          )}

          <form onSubmit={onSubmit} className="space-y-4">
            <div>
              <label htmlFor="login-email" className="block text-xs text-slate-400 mb-1">Email or Username</label>
              <input
                id="login-email"
                name="emailOrUsername"
                type="text"
                autoComplete="username"
                required
                value={emailOrUsername}
                onChange={(e) => setEmailOrUsername(e.target.value)}
                className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-sm text-slate-100 focus:outline-none focus:border-emerald-500"
                placeholder="trader@example.com"
              />
            </div>
            <div>
              <div className="flex items-center justify-between mb-1">
                <label htmlFor="login-password" className="block text-xs text-slate-400">Password</label>
                <button type="button" onClick={() => setShowForgot((v) => !v)} className="text-[11px] text-emerald-400 hover:underline">
                  Forgot password?
                </button>
              </div>
              <div className="relative">
                <input
                  id="login-password"
                  name="password"
                  type={showPassword ? 'text' : 'password'}
                  autoComplete="current-password"
                  required
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 pr-9 text-sm text-slate-100 focus:outline-none focus:border-emerald-500"
                  placeholder="••••••••"
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((v) => !v)}
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                  className="absolute right-2.5 top-2.5 text-slate-400 hover:text-slate-200"
                >
                  {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                </button>
              </div>
            </div>

            {showForgot && (
              <div className="p-2.5 rounded-lg bg-slate-950 border border-slate-800 text-[11px] text-slate-300 flex items-start gap-2">
                <Info className="w-3.5 h-3.5 text-sky-400 shrink-0 mt-0.5" />
                <span>In local zero-cost mode (no paid email gateway), update your password from Account Settings while signed in or contact your local administrator.</span>
              </div>
            )}

            <button
              type="submit"
              disabled={loading}
              className="w-full rounded-lg bg-emerald-500 hover:bg-emerald-400 text-slate-950 font-semibold py-2.5 text-sm transition-colors disabled:opacity-60"
            >
              {loading ? 'Signing in...' : 'Sign In'}
            </button>
          </form>

          <p className="mt-5 text-center text-xs text-slate-400">
            New to TradeX?{' '}
            <Link to="/register" className="text-emerald-400 hover:underline font-medium">
              Start 6-step guided onboarding
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
};
