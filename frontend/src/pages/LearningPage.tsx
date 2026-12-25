import React, { useEffect, useState } from 'react';
import { apiRequest } from '../services/api';

interface LearningModule {
  id: string;
  title: string;
  category: string;
  difficulty: string;
  durationMin: number;
  summary: string;
  contentMd: string;
}

export const LearningPage: React.FC = () => {
  const [modules, setModules] = useState<LearningModule[]>([]);
  const [selected, setSelected] = useState<LearningModule | null>(null);
  const [completedIds, setCompletedIds] = useState<Record<string, boolean>>({});

  useEffect(() => {
    apiRequest<LearningModule[]>('/learning/modules').then((m) => {
      setModules(m);
      setSelected(m[0] || null);
    }).catch(() => {});
  }, []);

  const markComplete = async (id: string) => {
    await apiRequest('/learning/progress', {
      method: 'POST',
      body: JSON.stringify({ moduleId: id, progressPct: 100 }),
    });
    setCompletedIds((prev) => ({ ...prev, [id]: true }));
  };

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-lg font-semibold">Financial Learning Centre</h1>
        <p className="text-xs text-slate-400">Original educational guides tied directly to TradeX features</p>
      </div>
      <div className="grid md:grid-cols-3 gap-4">
        <div className="space-y-2">
          {modules.map((m) => (
            <button key={m.id} onClick={() => setSelected(m)}
              className={`w-full text-left rounded-lg border p-3 transition-colors ${selected?.id === m.id ? 'border-emerald-500/50 bg-emerald-500/10' : 'border-slate-800 bg-slate-900/50 hover:bg-slate-800/50'}`}>
              <div className="text-[10px] text-emerald-400">{m.category} • {m.difficulty} • {m.durationMin}m</div>
              <div className="text-xs font-semibold text-slate-100 mt-0.5">{m.title}</div>
            </button>
          ))}
        </div>
        <div className="md:col-span-2 rounded-lg border border-slate-800 bg-slate-900/50 p-5">
          {selected ? (
            <div className="space-y-3">
              <div className="flex items-start justify-between gap-2">
                <div>
                  <h2 className="text-base font-bold text-slate-100">{selected.title}</h2>
                  <p className="text-xs text-slate-400 mt-1">{selected.summary}</p>
                </div>
                <button onClick={() => markComplete(selected.id)}
                  className={`px-3 py-1.5 rounded font-semibold text-xs shrink-0 ${completedIds[selected.id] ? 'bg-emerald-500/20 border border-emerald-500/40 text-emerald-300' : 'bg-emerald-500 text-slate-950'}`}>
                  {completedIds[selected.id] ? 'Completed ✓' : 'Mark Complete'}
                </button>
              </div>
              <pre className="whitespace-pre-wrap font-sans text-xs text-slate-300 leading-relaxed border-t border-slate-800 pt-3">
                {selected.contentMd}
              </pre>
            </div>
          ) : (
            <p className="text-xs text-slate-500">Select a module to start learning.</p>
          )}
        </div>
      </div>
    </div>
  );
};
