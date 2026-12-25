import React, { useEffect, useState } from 'react';
import { Sparkles } from 'lucide-react';
import { apiRequest } from '../services/api';

interface CoachData {
  engine: string;
  disclaimer: string;
  insights: { severity: string; title: string; message: string }[];
}

export const CoachPage: React.FC = () => {
  const [data, setData] = useState<CoachData | null>(null);
  useEffect(() => {
    apiRequest<CoachData>('/analytics/coach').then(setData).catch(() => {});
  }, []);

  return (
    <div className="space-y-4 max-w-3xl">
      <div>
        <h1 className="text-lg font-semibold flex items-center gap-2"><Sparkles className="w-5 h-5 text-emerald-400" /> Performance Coach</h1>
        <p className="text-xs text-slate-400">Local rule-based educational feedback on your simulated trading habits (zero paid AI APIs)</p>
      </div>
      <div className="space-y-3">
        {data?.insights.map((ins, idx) => (
          <div key={idx} className={`rounded-lg border p-4 ${ins.severity === 'WARNING' ? 'border-amber-500/40 bg-amber-500/10' : 'border-slate-800 bg-slate-900/60'}`}>
            <div className="text-xs font-bold text-slate-100">{ins.title}</div>
            <p className="text-xs text-slate-300 mt-1">{ins.message}</p>
          </div>
        ))}
      </div>
      <p className="text-[11px] text-slate-500">{data?.disclaimer}</p>
    </div>
  );
};
