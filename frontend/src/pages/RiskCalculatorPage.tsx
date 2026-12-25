import React, { useState } from 'react';
import { apiRequest } from '../services/api';
import { formatPrice } from '../utils/format';

interface RiskResult {
  riskPerShare: number;
  rewardPerShare: number;
  maxCapitalAtRisk: number;
  recommendedQuantity: number;
  positionValue: number;
  riskRewardRatio: number;
  riskMovePercent: number;
  rewardMovePercent: number;
  estimatedCharges: number;
  chargesNote: string;
}

export const RiskCalculatorPage: React.FC = () => {
  const [form, setForm] = useState({
    entryPrice: '1285',
    stopLossPrice: '1245',
    targetPrice: '1385',
    accountCapital: '5000000',
    riskPercent: '1',
    exchangeCode: 'NSE',
  });
  const [res, setRes] = useState<RiskResult | null>(null);

  const currency = ['NASDAQ', 'NYSE', 'CRYPTO'].includes(form.exchangeCode) ? 'USD' : 'INR';

  const calc = async (e: React.FormEvent) => {
    e.preventDefault();
    const data = await apiRequest<RiskResult>('/risk/calculate', {
      method: 'POST',
      body: JSON.stringify(form),
    });
    setRes(data);
  };

  return (
    <div className="space-y-4 max-w-4xl">
      <div>
        <h1 className="text-lg font-semibold">Advanced Risk &amp; Position Sizing Calculator</h1>
        <p className="text-xs text-slate-400">Exact BigDecimal backend calculation for capital at risk, R:R ratio, and simulated charges</p>
      </div>

      <div className="grid md:grid-cols-2 gap-4">
        <form onSubmit={calc} className="rounded-lg border border-slate-800 bg-slate-900/50 p-4 space-y-3">
          {([
            ['entryPrice', `Entry Price (${currency})`],
            ['stopLossPrice', `Stop-Loss Price (${currency})`],
            ['targetPrice', `Target Price (${currency})`],
            ['accountCapital', `Account Capital (${currency})`],
            ['riskPercent', 'Risk % per Trade'],
          ] as const).map(([key, label]) => (
            <div key={key}>
              <label htmlFor={`risk-${key}`} className="block text-xs text-slate-400 mb-1">{label}</label>
              <input id={`risk-${key}`} name={key} type="number" step="any" value={form[key]}
                onChange={(e) => setForm({ ...form, [key]: e.target.value })}
                className="w-full rounded bg-slate-950 border border-slate-700 px-3 py-2 text-xs tabular-nums" />
            </div>
          ))}
          <div>
            <label htmlFor="risk-exchange" className="block text-xs text-slate-400 mb-1">Exchange</label>
            <select id="risk-exchange" name="exchangeCode" value={form.exchangeCode} onChange={(e) => setForm({ ...form, exchangeCode: e.target.value })}
              className="w-full rounded bg-slate-950 border border-slate-700 px-3 py-2 text-xs">
              <option value="NSE">NSE (INR)</option>
              <option value="BSE">BSE (INR)</option>
              <option value="NASDAQ">NASDAQ (USD)</option>
              <option value="NYSE">NYSE (USD)</option>
              <option value="CRYPTO">CRYPTO (USD)</option>
            </select>
          </div>
          <button type="submit" className="w-full py-2.5 rounded-lg bg-emerald-500 hover:bg-emerald-400 text-slate-950 font-semibold text-xs">
            Calculate Position Size
          </button>
        </form>

        <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-4">
          <h2 className="text-sm font-semibold mb-3">Calculation Results ({currency})</h2>
          {res ? (
            <div className="space-y-2.5 text-xs">
              <div className="flex justify-between py-1.5 border-b border-slate-800"><span className="text-slate-400">Recommended Quantity</span><span className="font-bold text-emerald-400 tabular-nums">{res.recommendedQuantity}</span></div>
              <div className="flex justify-between py-1.5 border-b border-slate-800"><span className="text-slate-400">Position Value</span><span className="tabular-nums">{formatPrice(res.positionValue, currency)}</span></div>
              <div className="flex justify-between py-1.5 border-b border-slate-800"><span className="text-slate-400">Max Capital at Risk</span><span className="tabular-nums text-rose-400">{formatPrice(res.maxCapitalAtRisk, currency)}</span></div>
              <div className="flex justify-between py-1.5 border-b border-slate-800"><span className="text-slate-400">Risk / Share</span><span className="tabular-nums">{formatPrice(res.riskPerShare, currency)} ({res.riskMovePercent}%)</span></div>
              <div className="flex justify-between py-1.5 border-b border-slate-800"><span className="text-slate-400">Reward / Share</span><span className="tabular-nums">{formatPrice(res.rewardPerShare, currency)} ({res.rewardMovePercent}%)</span></div>
              <div className="flex justify-between py-1.5 border-b border-slate-800"><span className="text-slate-400">Risk : Reward Ratio</span><span className="font-bold text-sky-400 tabular-nums">1 : {res.riskRewardRatio}</span></div>
              <div className="flex justify-between py-1.5"><span className="text-slate-400">Estimated Charges</span><span className="tabular-nums">{formatPrice(res.estimatedCharges, currency)}</span></div>
              <p className="text-[11px] text-slate-500 pt-2">{res.chargesNote}</p>
            </div>
          ) : (
            <p className="text-xs text-slate-500">Enter your trade parameters and click Calculate to view optimal position sizing.</p>
          )}
        </div>
      </div>
    </div>
  );
};
