import React, { useEffect, useState } from 'react';
import { Bell, CheckCheck, Trash2 } from 'lucide-react';
import { Link } from 'react-router-dom';
import { apiRequest } from '../services/api';

interface NotificationItem {
  id: string;
  category: string;
  title: string;
  message: string;
  symbol?: string;
  exchangeCode?: string;
  read: boolean;
  createdAt: string;
}

export const NotificationsPage: React.FC = () => {
  const [items, setItems] = useState<NotificationItem[]>([]);

  const load = async () => {
    const res = await apiRequest<{ content: NotificationItem[] }>('/notifications?page=0&size=50').catch(() => ({ content: [] }));
    setItems(res.content || []);
  };

  useEffect(() => { load(); }, []);

  const markRead = async (id: string) => {
    await apiRequest(`/notifications/${id}/read`, { method: 'PATCH' });
    load();
  };

  const markAllRead = async () => {
    await apiRequest('/notifications/read-all', { method: 'POST' });
    load();
  };

  const remove = async (id: string) => {
    await apiRequest(`/notifications/${id}`, { method: 'DELETE' });
    load();
  };

  return (
    <div className="space-y-4 max-w-4xl">
      <div className="flex items-center justify-between gap-3">
        <div>
          <h1 className="text-lg font-semibold flex items-center gap-2"><Bell className="w-4 h-4 text-sky-400" /> Notifications</h1>
          <p className="text-xs text-slate-400">Persistent in-app alert and account notifications</p>
        </div>
        <button type="button" onClick={markAllRead} className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded bg-slate-900 border border-slate-700 hover:bg-slate-800 text-xs text-slate-200">
          <CheckCheck className="w-3.5 h-3.5" /> Mark all read
        </button>
      </div>

      <div className="space-y-2">
        {items.map((n) => (
          <div key={n.id} className={`rounded-lg border p-3.5 text-xs flex items-start justify-between gap-3 ${n.read ? 'border-slate-800 bg-slate-900/40' : 'border-emerald-500/30 bg-emerald-500/5'}`}>
            <div className="space-y-1">
              <div className="flex items-center gap-2">
                <span className="font-semibold text-slate-100">{n.title}</span>
                {!n.read && <span className="px-1.5 py-0.5 rounded bg-emerald-500/20 text-emerald-300 text-[9px] font-semibold">NEW</span>}
              </div>
              <p className="text-slate-300">{n.message}</p>
              <div className="flex items-center gap-3 text-[10px] text-slate-500">
                <span>{new Date(n.createdAt).toLocaleString()}</span>
                {n.symbol && n.exchangeCode && (
                  <Link to={`/markets/${n.exchangeCode}/${n.symbol}`} className="text-sky-400 hover:underline">View {n.symbol}</Link>
                )}
              </div>
            </div>
            <div className="flex items-center gap-2 shrink-0">
              {!n.read && <button type="button" onClick={() => markRead(n.id)} className="text-emerald-400 hover:underline">Read</button>}
              <button type="button" onClick={() => remove(n.id)} aria-label={`Delete notification ${n.title}`} className="text-rose-400 hover:text-rose-300"><Trash2 className="w-3.5 h-3.5" /></button>
            </div>
          </div>
        ))}
        {items.length === 0 && (
          <div className="rounded-lg border border-dashed border-slate-700 p-8 text-center text-xs text-slate-500">
            No notifications yet. Triggered price alerts will appear here.
          </div>
        )}
      </div>
    </div>
  );
};
