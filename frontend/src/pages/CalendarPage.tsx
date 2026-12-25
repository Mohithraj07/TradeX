import React, { useEffect, useState } from 'react';
import { apiRequest } from '../services/api';

interface CalPayload {
  notice: string;
  events: { eventName: string; country: string; category: string; importance: string; actualValue: string; forecastValue: string; previousValue: string; source: string }[];
}

export const CalendarPage: React.FC = () => {
  const [data, setData] = useState<CalPayload | null>(null);
  useEffect(() => { apiRequest<CalPayload>('/calendar').then(setData).catch(() => {}); }, []);

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-lg font-semibold">Economic Calendar</h1>
        <p className="text-xs text-slate-400">{data?.notice}</p>
      </div>
      <div className="rounded-lg border border-slate-800 bg-slate-900/50 overflow-x-auto">
        <table className="w-full text-xs">
          <thead className="bg-slate-950/70 text-slate-400">
            <tr>
              <th className="text-left px-4 py-2.5">Event</th>
              <th className="text-left px-4 py-2.5">Country</th>
              <th className="text-left px-4 py-2.5">Importance</th>
              <th className="text-left px-4 py-2.5">Actual</th>
              <th className="text-left px-4 py-2.5">Forecast</th>
              <th className="text-left px-4 py-2.5">Source</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-800/70">
            {data?.events.map((e, idx) => (
              <tr key={idx}>
                <td className="px-4 py-2.5 font-medium text-slate-100">{e.eventName}</td>
                <td className="px-4 py-2.5 text-slate-300">{e.country}</td>
                <td className="px-4 py-2.5"><span className="px-1.5 py-0.5 rounded bg-amber-500/15 text-amber-300 text-[10px]">{e.importance}</span></td>
                <td className="px-4 py-2.5 text-slate-500">{e.actualValue}</td>
                <td className="px-4 py-2.5 text-slate-500">{e.forecastValue}</td>
                <td className="px-4 py-2.5 text-slate-400">{e.source}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
