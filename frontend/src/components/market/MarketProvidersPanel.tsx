import React, { useEffect, useState } from 'react';
import { Server, AlertCircle, RotateCw } from 'lucide-react';
import { apiRequest } from '../../services/api';
import type { MarketDataProviderDto } from '../../types';

const provenanceStyle = (classification: string) => {
  switch (classification) {
    case 'LIVE':
      return 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30';
    case 'DELAYED':
      return 'bg-sky-500/15 text-sky-300 border-sky-500/30';
    case 'HISTORICAL':
      return 'bg-indigo-500/15 text-indigo-300 border-indigo-500/30';
    default:
      return 'bg-amber-500/15 text-amber-300 border-amber-500/30';
  }
};

const healthStyle = (status: string) => {
  switch (status) {
    case 'HEALTHY':
      return 'text-emerald-400';
    case 'DEGRADED':
      return 'text-amber-400';
    case 'UNAVAILABLE':
      return 'text-rose-400';
    case 'DISABLED':
      return 'text-slate-500';
    default:
      return 'text-slate-400';
  }
};

export const MarketProvidersPanel: React.FC = () => {
  const [providers, setProviders] = useState<MarketDataProviderDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = () => {
    setLoading(true);
    setError(null);
    apiRequest<MarketDataProviderDto[]>('/markets/providers')
      .then(setProviders)
      .catch((err) => setError(err instanceof Error ? err.message : 'Unable to load provider status'))
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    load();
  }, []);

  return (
    <section
      className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 space-y-3"
      aria-label="Market data providers"
    >
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <Server className="w-4 h-4 text-sky-400" aria-hidden="true" />
          <div>
            <h2 className="text-sm font-semibold">Data Providers &amp; Provenance</h2>
            <p className="text-[11px] text-slate-400">
              Free public feeds and local simulators. NSE/BSE/US intraday equities use SIMULATED data, never labeled LIVE.
            </p>
          </div>
        </div>
        <button
          type="button"
          onClick={load}
          className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded border border-slate-700 bg-slate-950 hover:bg-slate-800 text-[11px] text-slate-300"
        >
          <RotateCw className="w-3 h-3" aria-hidden="true" />
          Refresh
        </button>
      </div>

      {loading && (
        <div className="text-xs text-slate-400 py-3 text-center">Loading provider status...</div>
      )}

      {!loading && error && (
        <div
          role="alert"
          className="rounded border border-rose-500/30 bg-rose-500/10 p-3 flex items-center justify-between gap-3 text-xs text-rose-300"
        >
          <span className="inline-flex items-center gap-1.5">
            <AlertCircle className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
            {error}
          </span>
          <button
            type="button"
            onClick={load}
            className="px-2 py-1 rounded bg-rose-500/20 hover:bg-rose-500/30 text-rose-200 font-medium"
          >
            Retry
          </button>
        </div>
      )}

      {!loading && !error && providers.length === 0 && (
        <div className="text-xs text-slate-500 py-3 text-center">No market data providers registered.</div>
      )}

      {!loading && !error && providers.length > 0 && (
        <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-4 gap-3">
          {providers.map((p) => (
            <div key={p.code} className="rounded-lg border border-slate-800 bg-slate-950/60 p-3 space-y-2 text-xs">
              <div className="flex items-start justify-between gap-2">
                <div>
                  <div className="font-semibold text-slate-100">{p.displayName}</div>
                  <div className="text-[10px] text-slate-500">{p.supportedExchanges.join(', ')}</div>
                </div>
                <span className={`px-1.5 py-0.5 rounded border text-[9px] font-semibold ${provenanceStyle(p.dataClassification)}`}>
                  {p.dataClassification}
                </span>
              </div>
              <div className="flex items-center justify-between text-[11px]">
                <span className="text-slate-400">Status</span>
                <span className={`font-semibold ${healthStyle(p.healthStatus)}`}>{p.healthStatus}</span>
              </div>
              <div className="text-[10px] text-slate-400 line-clamp-2">
                {p.statusMessage || p.rateLimitNote || 'No recent status message'}
              </div>
            </div>
          ))}
        </div>
      )}
    </section>
  );
};
