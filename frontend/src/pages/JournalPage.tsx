import React, { useEffect, useState } from 'react';
import { apiRequest } from '../services/api';

interface JournalItem {
  id: string;
  symbol?: string;
  strategy?: string;
  entryReason?: string;
  lessonsLearned?: string;
  sentiment?: string;
  createdAt: string;
}

export const JournalPage: React.FC = () => {
  const [items, setItems] = useState<JournalItem[]>([]);
  const [symbol, setSymbol] = useState('');
  const [strategy, setStrategy] = useState('');
  const [entryReason, setEntryReason] = useState('');
  const [lessonsLearned, setLessonsLearned] = useState('');

  const load = () => apiRequest<JournalItem[]>('/journal').then(setItems).catch(() => {});
  useEffect(() => { load(); }, []);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    await apiRequest('/journal', {
      method: 'POST',
      body: JSON.stringify({ symbol, strategy, entryReason, lessonsLearned, sentiment: 'NEUTRAL' }),
    });
    setSymbol(''); setStrategy(''); setEntryReason(''); setLessonsLearned('');
    load();
  };

  return (
    <div className="space-y-4 max-w-4xl">
      <div>
        <h1 className="text-lg font-semibold">Trading Journal</h1>
        <p className="text-xs text-slate-400">Private trade reflections, strategies, and lessons learned</p>
      </div>
      <form onSubmit={submit} className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 space-y-3">
        <div className="grid grid-cols-2 gap-3">
          <input id="journal-symbol" name="symbol" aria-label="Symbol" value={symbol} onChange={(e) => setSymbol(e.target.value.toUpperCase())} placeholder="Symbol (e.g. RELIANCE)" className="rounded bg-slate-950 border border-slate-700 px-3 py-2 text-xs" />
          <input id="journal-strategy" name="strategy" aria-label="Strategy" value={strategy} onChange={(e) => setStrategy(e.target.value)} placeholder="Strategy (e.g. Breakout)" className="rounded bg-slate-950 border border-slate-700 px-3 py-2 text-xs" />
        </div>
        <textarea id="journal-entry" name="entryReason" aria-label="Entry reason" value={entryReason} onChange={(e) => setEntryReason(e.target.value)} placeholder="Why did you take this trade?" rows={2} className="w-full rounded bg-slate-950 border border-slate-700 px-3 py-2 text-xs" />
        <textarea id="journal-lessons" name="lessonsLearned" aria-label="Lessons learned" value={lessonsLearned} onChange={(e) => setLessonsLearned(e.target.value)} placeholder="Lessons learned / notes..." rows={2} className="w-full rounded bg-slate-950 border border-slate-700 px-3 py-2 text-xs" />
        <button type="submit" className="px-4 py-2 rounded bg-emerald-500 text-slate-950 font-semibold text-xs">Save Entry</button>
      </form>
      <div className="space-y-2.5">
        {items.map((j) => (
          <div key={j.id} className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 text-xs space-y-1">
            <div className="flex justify-between">
              <span className="font-bold text-slate-100">{j.symbol || 'General'} • {j.strategy || 'Notes'}</span>
              <span className="text-slate-500">{new Date(j.createdAt).toLocaleString()}</span>
            </div>
            {j.entryReason && <p className="text-slate-300"><strong>Entry:</strong> {j.entryReason}</p>}
            {j.lessonsLearned && <p className="text-emerald-300/90"><strong>Lesson:</strong> {j.lessonsLearned}</p>}
          </div>
        ))}
        {items.length === 0 && <p className="text-xs text-slate-500">No journal entries yet.</p>}
      </div>
    </div>
  );
};
