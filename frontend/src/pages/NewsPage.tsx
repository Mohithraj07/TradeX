import React, { useEffect, useState } from 'react';
import { apiRequest } from '../services/api';

interface NewsPayload {
  source: string;
  notice: string;
  items: { id: string; headline: string; publisher: string; category: string; symbols: string; publishedAt: string }[];
}

export const NewsPage: React.FC = () => {
  const [data, setData] = useState<NewsPayload | null>(null);
  useEffect(() => { apiRequest<NewsPayload>('/news').then(setData).catch(() => {}); }, []);

  return (
    <div className="space-y-4 max-w-4xl">
      <div>
        <h1 className="text-lg font-semibold">Market News &amp; Events</h1>
        <p className="text-xs text-slate-400">{data?.notice}</p>
      </div>
      <div className="space-y-2.5">
        {data?.items.map((n) => (
          <div key={n.id} className="rounded-lg border border-slate-800 bg-slate-900/50 p-4">
            <div className="flex items-center gap-2 text-[10px] text-slate-400">
              <span className="px-1.5 py-0.5 rounded bg-slate-800 text-emerald-300">{n.category}</span>
              <span>{n.publisher}</span>
              <span>• {n.symbols}</span>
            </div>
            <h2 className="text-sm font-semibold text-slate-100 mt-1.5">{n.headline}</h2>
          </div>
        ))}
      </div>
    </div>
  );
};
