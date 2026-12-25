export function formatINR(value: number | undefined | null): string {
  const num = Number(value ?? 0);
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 2,
    minimumFractionDigits: 2,
  }).format(Number.isFinite(num) ? num : 0);
}

export function formatPrice(value: number | undefined | null, currency = 'INR'): string {
  const num = Number(value ?? 0);
  const symbol = currency === 'INR' ? '₹' : '$';
  const locale = currency === 'INR' ? 'en-IN' : 'en-US';
  return `${symbol}${new Intl.NumberFormat(locale, {
    minimumFractionDigits: 2,
    maximumFractionDigits: num < 10 ? 4 : 2,
  }).format(Number.isFinite(num) ? num : 0)}`;
}

export function formatPct(value: number | undefined | null): string {
  const num = Number(value ?? 0);
  const sign = num > 0 ? '+' : '';
  return `${sign}${num.toFixed(2)}%`;
}

export function freshnessBadgeClass(freshness: string | undefined): string {
  switch ((freshness || '').toUpperCase()) {
    case 'LIVE':
      return 'bg-emerald-500/15 text-emerald-400 border-emerald-500/30';
    case 'DELAYED':
    case 'DAILY_REFERENCE':
      return 'bg-amber-500/15 text-amber-400 border-amber-500/30';
    case 'HISTORICAL':
    case 'HISTORICAL_REPLAY':
      return 'bg-sky-500/15 text-sky-400 border-sky-500/30';
    case 'SIMULATED':
      return 'bg-indigo-500/15 text-indigo-300 border-indigo-500/30';
    default:
      return 'bg-slate-500/15 text-slate-400 border-slate-500/30';
  }
}
