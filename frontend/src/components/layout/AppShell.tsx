import React, { useEffect, useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import {
  LayoutDashboard,
  Globe2,
  CandlestickChart,
  ClipboardList,
  Briefcase,
  Bookmark,
  Newspaper,
  Grid,
  CalendarDays,
  Calculator,
  Sparkles,
  BarChart3,
  BookOpen,
  History,
  GraduationCap,
  Settings,
  LogOut,
  Sun,
  Moon,
  ShieldCheck,
  Menu,
  X,
  Bell,
  ShieldAlert,
} from 'lucide-react';
import { useAuthStore } from '../../store/useAuthStore';
import { apiRequest } from '../../services/api';
import { formatPct } from '../../utils/format';

interface IndexQuote {
  symbol: string;
  exchangeCode: string;
  lastPrice: number;
  changePercent: number;
  freshness: string;
}

const NAV_ITEMS = [
  { to: '/', label: 'Dashboard', icon: LayoutDashboard },
  { to: '/markets', label: 'Markets', icon: Globe2 },
  { to: '/trading', label: 'Trading Terminal', icon: CandlestickChart },
  { to: '/orders', label: 'Orders', icon: ClipboardList },
  { to: '/holdings', label: 'Holdings', icon: Briefcase },
  { to: '/watchlists', label: 'Watchlists', icon: Bookmark },
  { to: '/alerts', label: 'Price Alerts', icon: Bell },
  { to: '/notifications', label: 'Notifications', icon: Bell },
  { to: '/heatmap', label: 'Market Heatmap', icon: Grid },
  { to: '/simulation', label: 'Replay Simulator', icon: History },
  { to: '/risk-calculator', label: 'Risk Calculator', icon: Calculator },
  { to: '/risk-analytics', label: 'Risk Analytics', icon: ShieldAlert },
  { to: '/coach', label: 'Performance Coach', icon: Sparkles },
  { to: '/analytics', label: 'Analytics', icon: BarChart3 },
  { to: '/journal', label: 'Trading Journal', icon: BookOpen },
  { to: '/news', label: 'News & Events', icon: Newspaper },
  { to: '/calendar', label: 'Econ Calendar', icon: CalendarDays },
  { to: '/learning', label: 'Learning Centre', icon: GraduationCap },
  { to: '/settings', label: 'Settings', icon: Settings },
];

export const AppShell: React.FC = () => {
  const { user, clearAuth, theme, toggleTheme } = useAuthStore();
  const navigate = useNavigate();
  const [indices, setIndices] = useState<IndexQuote[]>([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  useEffect(() => {
    let active = true;
    const load = () => {
      apiRequest<IndexQuote[]>('/markets/indices')
        .then((data) => { if (active) setIndices(data); })
        .catch(() => {});
    };
    const loadUnread = () => {
      apiRequest<{ unreadCount: number }>('/notifications/unread-count')
        .then((res) => { if (active) setUnreadCount(res.unreadCount ?? 0); })
        .catch(() => {});
    };
    load();
    loadUnread();
    const id = setInterval(load, 8000);
    const notifId = setInterval(loadUnread, 30000);
    return () => { active = false; clearInterval(id); clearInterval(notifId); };
  }, []);

  const handleLogout = async () => {
    try { await apiRequest('/auth/logout', { method: 'POST' }); } catch {}
    clearAuth();
    navigate('/login');
  };

  return (
    <div className="flex h-screen overflow-hidden bg-slate-950 text-slate-100">
      {/* Sidebar Navigation */}
      <aside className="hidden md:flex w-60 flex-col border-r border-slate-800/80 bg-slate-950">
        <div className="flex h-14 items-center gap-2.5 px-4 border-b border-slate-800/80">
          <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-emerald-500/20 border border-emerald-500/40 text-emerald-400 font-bold">
            TX
          </div>
          <div>
            <div className="font-semibold tracking-tight text-sm leading-none">TradeX</div>
            <div className="text-[10px] text-amber-400 font-medium tracking-wider mt-0.5 flex items-center gap-1">
              <ShieldCheck className="w-3 h-3" /> PAPER MODE
            </div>
          </div>
        </div>

        <nav className="flex-1 overflow-y-auto px-2 py-3 space-y-0.5">
          {NAV_ITEMS.map(({ to, label, icon: Icon }) => (
            <NavLink
              key={to}
              to={to}
              end={to === '/'}
              className={({ isActive }) =>
                `flex items-center gap-2.5 px-3 py-2 rounded-md text-xs font-medium transition-colors ${
                  isActive
                    ? 'bg-emerald-500/15 text-emerald-300 border border-emerald-500/25'
                    : 'text-slate-400 hover:bg-slate-900 hover:text-slate-200 border border-transparent'
                }`
              }
            >
              <Icon className="w-4 h-4 shrink-0" />
              <span className="truncate">{label}</span>
            </NavLink>
          ))}
        </nav>

        <div className="border-t border-slate-800/80 p-3 space-y-2">
          <div className="px-2 py-1.5 rounded bg-slate-900/70 border border-slate-800">
            <div className="text-xs font-medium text-slate-200 truncate">{user?.fullName || user?.username}</div>
            <div className="text-[11px] text-slate-500 truncate">{user?.email}</div>
          </div>
          <div className="flex items-center gap-2">
            <button
              onClick={toggleTheme}
              className="flex-1 flex items-center justify-center gap-1.5 px-2.5 py-1.5 rounded text-xs bg-slate-900 hover:bg-slate-800 border border-slate-800 text-slate-300"
            >
              {theme === 'dark' ? <Sun className="w-3.5 h-3.5" /> : <Moon className="w-3.5 h-3.5" />}
              {theme === 'dark' ? 'Light' : 'Dark'}
            </button>
            <button
              onClick={handleLogout}
              className="flex items-center justify-center gap-1.5 px-2.5 py-1.5 rounded text-xs bg-rose-500/10 hover:bg-rose-500/20 border border-rose-500/30 text-rose-300"
              title="Log out"
            >
              <LogOut className="w-3.5 h-3.5" />
            </button>
          </div>
        </div>
      </aside>

      {/* Mobile Drawer Navigation */}
      {mobileMenuOpen && (
        <div className="fixed inset-0 z-50 md:hidden flex">
          <div className="w-64 bg-slate-950 border-r border-slate-800 flex flex-col h-full">
            <div className="flex h-14 items-center justify-between px-4 border-b border-slate-800">
              <span className="font-semibold text-sm text-emerald-400">TradeX</span>
              <button onClick={() => setMobileMenuOpen(false)} aria-label="Close navigation menu" className="text-slate-400 hover:text-slate-100">
                <X className="w-5 h-5" />
              </button>
            </div>
            <nav className="flex-1 overflow-y-auto px-2 py-3 space-y-0.5">
              {NAV_ITEMS.map(({ to, label, icon: Icon }) => (
                <NavLink
                  key={to}
                  to={to}
                  end={to === '/'}
                  onClick={() => setMobileMenuOpen(false)}
                  className={({ isActive }) =>
                    `flex items-center gap-2.5 px-3 py-2 rounded-md text-xs font-medium transition-colors ${
                      isActive
                        ? 'bg-emerald-500/15 text-emerald-300 border border-emerald-500/25'
                        : 'text-slate-400 hover:bg-slate-900 hover:text-slate-200 border border-transparent'
                    }`
                  }
                >
                  <Icon className="w-4 h-4 shrink-0" />
                  <span className="truncate">{label}</span>
                </NavLink>
              ))}
            </nav>
          </div>
          <div className="flex-1 bg-black/60" onClick={() => setMobileMenuOpen(false)} />
        </div>
      )}

      {/* Main Content */}
      <div className="flex-1 flex flex-col min-w-0">
        {/* Top Ticker Bar */}
        <header className="h-14 shrink-0 flex items-center justify-between px-3 md:px-4 border-b border-slate-800/80 bg-slate-950/90 backdrop-blur gap-3">
          <button
            onClick={() => setMobileMenuOpen(true)}
            aria-label="Open navigation menu"
            className="md:hidden p-1.5 rounded bg-slate-900 border border-slate-800 text-slate-300 shrink-0"
          >
            <Menu className="w-4 h-4" />
          </button>
          <div className="flex items-center gap-4 overflow-x-auto no-scrollbar min-w-0">
            {indices.map((idx) => {
              const up = Number(idx.changePercent) >= 0;
              return (
                <div key={`${idx.exchangeCode}-${idx.symbol}`} className="flex items-center gap-2 shrink-0 text-xs">
                  <span className="font-semibold text-slate-300">{idx.symbol}</span>
                  <span className="tabular-nums text-slate-100">{Number(idx.lastPrice).toLocaleString('en-IN', { maximumFractionDigits: 2 })}</span>
                  <span className={`tabular-nums text-[11px] font-medium ${up ? 'text-emerald-400' : 'text-rose-400'}`}>
                    {formatPct(idx.changePercent)}
                  </span>
                </div>
              );
            })}
          </div>
          <div className="flex items-center gap-2 shrink-0">
            <NavLink
              to="/notifications"
              aria-label={`Notifications (${unreadCount} unread)`}
              className="relative p-1.5 rounded-lg bg-slate-900 border border-slate-800 hover:bg-slate-800 text-slate-300"
            >
              <Bell className="w-4 h-4" aria-hidden="true" />
              {unreadCount > 0 && (
                <span className="absolute -top-1 -right-1 min-w-[16px] h-4 px-1 rounded-full bg-emerald-500 text-slate-950 text-[10px] font-bold flex items-center justify-center">
                  {unreadCount > 99 ? '99+' : unreadCount}
                </span>
              )}
            </NavLink>
            <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold border border-amber-500/35 bg-amber-500/10 text-amber-300">
              PAPER TRADING ONLY
            </span>
          </div>
        </header>

        <main className="flex-1 overflow-y-auto p-4 md:p-5 bg-slate-950">
          <Outlet />
        </main>
      </div>
    </div>
  );
};
