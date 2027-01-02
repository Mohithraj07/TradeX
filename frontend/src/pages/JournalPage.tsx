import React, { useEffect, useState } from 'react';
import { apiRequest } from '../services/api';
import { formatINR } from '../utils/format';

interface JournalItem {
  id: string;
  symbol?: string;
  strategy?: string;
  entryType?: string;
  entryReason?: string;
  lessonsLearned?: string;
  mistakeTags?: string;
  rating?: number;
  reviewStatus?: string;
  sentiment?: string;
  createdAt: string;
}

interface JournalInsights {
  totalEntries: number;
  reviewedEntries: number;
  unreviewedEntries: number;
  tradesWithJournalEntries: number;
  averageRating?: number;
  linkedRealizedPnlInr: number;
  disclaimer: string;
}

interface StrategyInsight {
  strategy: string;
  entryCount: number;
  linkedTradeCount: number;
  winningLinkedTrades: number;
  linkedRealizedPnlInr: number;
}

export const JournalPage: React.FC = () => {
  const [items, setItems] = useState<JournalItem[]>([]);
  const [insights, setInsights] = useState<JournalInsights | null>(null);
  const [strategies, setStrategies] = useState<StrategyInsight[]>([]);
  const [mistakes, setMistakes] = useState<{ mistakeTag: string; count: number }[]>([]);

  const [symbol, setSymbol] = useState('');
  const [strategy, setStrategy] = useState('');
  const [mistakeTags, setMistakeTags] = useState('');
  const [rating, setRating] = useState('4');
  const [reviewStatus, setReviewStatus] = useState('REVIEWED');
  const [entryReason, setEntryReason] = useState('');
  const [lessonsLearned, setLessonsLearned] = useState('');

  const load = async () => {
    const [j, i, s, m] = await Promise.all([
      apiRequest<JournalItem[]>('/journal').catch(() => []),
      apiRequest<JournalInsights>('/journal/insights').catch(() => null),
      apiRequest<StrategyInsight[]>('/journal/insights/strategies').catch(() => []),
      apiRequest<{ mistakeTag: string; count: number }[]>('/journal/insights/mistakes').catch(() => []),
    ]);
    setItems(j);
    setInsights(i);
    setStrategies(s);
    setMistakes(m);
  };
  useEffect(() => { load(); }, []);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    await apiRequest('/journal', {
      method: 'POST',
      body: JSON.stringify({
        symbol,
        strategy,
        mistakeTags,
        rating: Number(rating),
        reviewStatus,
        entryReason,
        lessonsLearned,
        sentiment: 'NEUTRAL',
      }),
    });
    setSymbol(''); setStrategy(''); setMistakeTags(''); setEntryReason(''); setLessonsLearned('');
    load();
  };

  return (
    <div className="space-y-4 max-w-5xl">
      <div>
        <h1 className="text-lg font-semibold">Trading Journal &amp; Intelligence</h1>
        <p className="text-xs text-slate-400">Private trade reflections, strategy metrics, mistake tracking &amp; linked P&amp;L insights</p>
      </div>

      {insights && (
        <div className="grid grid-cols-2 md:grid-cols-4 gap-3 text-xs">
          <div className="rounded-lg border border-slate-800 bg-slate-900/60 p-3">
            <div className="text-slate-400">Total / Reviewed</div>
            <div className="text-base font-bold tabular-nums mt-1">{insights.totalEntries} / {insights.reviewedEntries}</div>
          </div>
          <div className="rounded-lg border border-slate-800 bg-slate-900/60 p-3">
            <div className="text-slate-400">Linked Trades</div>
            <div className="text-base font-bold tabular-nums mt-1">{insights.tradesWithJournalEntries}</div>
          </div>
          <div className="rounded-lg border border-slate-800 bg-slate-900/60 p-3">
            <div className="text-slate-400">Average Rating</div>
            <div className="text-base font-bold tabular-nums mt-1">{insights.averageRating ?? '—'} / 5</div>
          </div>
          <div className="rounded-lg border border-slate-800 bg-slate-900/60 p-3">
            <div className="text-slate-400">Linked Realized P&amp;L</div>
            <div className="text-base font-bold tabular-nums mt-1">{formatINR(insights.linkedRealizedPnlInr)}</div>
          </div>
        </div>
      )}

      <form onSubmit={submit} className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 space-y-3 text-xs">
        <div className="grid grid-cols-2 md:grid-cols-4 gap-2.5">
          <input id="journal-symbol" name="symbol" aria-label="Symbol" value={symbol} onChange={(e) => setSymbol(e.target.value.toUpperCase())} placeholder="Symbol (e.g. RELIANCE)" className="rounded bg-slate-950 border border-slate-700 px-3 py-2" />
          <input id="journal-strategy" name="strategy" aria-label="Strategy" value={strategy} onChange={(e) => setStrategy(e.target.value)} placeholder="Strategy (e.g. Breakout)" className="rounded bg-slate-950 border border-slate-700 px-3 py-2" />
          <input id="journal-mistakes" name="mistakeTags" aria-label="Mistake tags" value={mistakeTags} onChange={(e) => setMistakeTags(e.target.value)} placeholder="Mistakes (comma-sep)" className="rounded bg-slate-950 border border-slate-700 px-3 py-2" />
          <div className="flex gap-2">
            <select id="journal-rating" name="rating" aria-label="Rating" value={rating} onChange={(e) => setRating(e.target.value)} className="rounded bg-slate-950 border border-slate-700 px-2 py-2 flex-1">
              {[1, 2, 3, 4, 5].map((r) => <option key={r} value={r}>{r}★</option>)}
            </select>
            <select id="journal-review-status" name="reviewStatus" aria-label="Review status" value={reviewStatus} onChange={(e) => setReviewStatus(e.target.value)} className="rounded bg-slate-950 border border-slate-700 px-2 py-2 flex-1">
              <option value="OPEN">OPEN</option>
              <option value="REVIEWED">REVIEWED</option>
            </select>
          </div>
        </div>
        <textarea id="journal-entry" name="entryReason" aria-label="Entry reason" value={entryReason} onChange={(e) => setEntryReason(e.target.value)} placeholder="Why did you take this trade?" rows={2} className="w-full rounded bg-slate-950 border border-slate-700 px-3 py-2" />
        <textarea id="journal-lessons" name="lessonsLearned" aria-label="Lessons learned" value={lessonsLearned} onChange={(e) => setLessonsLearned(e.target.value)} placeholder="Lessons learned / notes..." rows={2} className="w-full rounded bg-slate-950 border border-slate-700 px-3 py-2" />
        <button type="submit" className="px-4 py-2 rounded bg-emerald-500 text-slate-950 font-semibold">Save Entry</button>
      </form>

      {(strategies.length > 0 || mistakes.length > 0) && (
        <div className="grid md:grid-cols-2 gap-4 text-xs">
          <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 space-y-2">
            <h2 className="font-semibold text-sm">Strategy Breakdown</h2>
            {strategies.map((s) => (
              <div key={s.strategy} className="flex justify-between py-1 border-b border-slate-800/50">
                <span>{s.strategy} ({s.entryCount})</span>
                <span className="tabular-nums">{formatINR(s.linkedRealizedPnlInr)}</span>
              </div>
            ))}
          </div>
          <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 space-y-2">
            <h2 className="font-semibold text-sm">Mistake Frequency</h2>
            {mistakes.length === 0 ? <p className="text-slate-500">No mistake tags recorded.</p> : mistakes.map((m) => (
              <div key={m.mistakeTag} className="flex justify-between py-1 border-b border-slate-800/50">
                <span>{m.mistakeTag}</span>
                <span className="tabular-nums font-semibold">{m.count}</span>
              </div>
            ))}
          </div>
        </div>
      )}

      <div className="space-y-2.5">
        {items.map((j) => (
          <div key={j.id} className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 text-xs space-y-1">
            <div className="flex flex-wrap justify-between gap-2">
              <span className="font-bold text-slate-100">
                {j.symbol || 'General'} • {j.strategy || 'Notes'}
                {j.rating != null && <span className="ml-2 text-amber-300">{j.rating}★</span>}
                {j.reviewStatus && <span className="ml-2 px-1.5 py-0.5 rounded bg-slate-800 text-[9px] text-slate-300">{j.reviewStatus}</span>}
              </span>
              <span className="text-slate-500">{new Date(j.createdAt).toLocaleString()}</span>
            </div>
            {j.entryReason && <p className="text-slate-300"><strong>Entry:</strong> {j.entryReason}</p>}
            {j.mistakeTags && <p className="text-rose-300/90"><strong>Mistakes:</strong> {j.mistakeTags}</p>}
            {j.lessonsLearned && <p className="text-emerald-300/90"><strong>Lesson:</strong> {j.lessonsLearned}</p>}
          </div>
        ))}
        {items.length === 0 && <p className="text-xs text-slate-500">No journal entries yet.</p>}
      </div>
    </div>
  );
};
