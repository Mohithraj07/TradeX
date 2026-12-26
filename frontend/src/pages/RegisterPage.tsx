import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  ShieldCheck,
  AlertCircle,
  ArrowLeft,
  ArrowRight,
  CheckCircle2,
  Eye,
  EyeOff,
  Lock,
  Sparkles,
} from 'lucide-react';
import { apiRequest } from '../services/api';
import { useAuthStore } from '../store/useAuthStore';
import type { UserSummary } from '../types';
import { formatINR } from '../utils/format';

interface AuthPayload {
  accessToken: string;
  refreshToken: string;
  user: UserSummary;
}

const STEPS = [
  'Personal',
  'Experience',
  'Financial',
  'Account',
  'Learning',
  'Confirm',
];

const CAPITAL_PRESETS = [100000, 500000, 1000000, 5000000];
const MARKETS = ['NSE', 'BSE', 'NASDAQ', 'NYSE', 'CRYPTO'];
const STYLES = ['INTRADAY', 'SWING', 'POSITIONAL', 'LONG_TERM', 'EXPERIMENTATION'];
const GOALS = [
  'Learn trading',
  'Practise trading',
  'Test strategies',
  'Improve risk management',
  'Learn investing',
  'Understand financial markets',
];
const LEARNING_METHODS = ['Video lessons', 'Written lessons', 'Interactive charts', 'Practical simulations', 'Quizzes', 'AI-assisted explanations'];
const LEARNING_GOALS = [
  'Stock market fundamentals',
  'Indian stock markets',
  'Technical analysis',
  'Fundamental analysis',
  'Portfolio construction',
  'Risk management',
  'Trading psychology',
  'Cryptocurrency',
  'Strategy development',
  'Long-term investing',
];

export const RegisterPage: React.FC = () => {
  const [step, setStep] = useState(0);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [showPassword, setShowPassword] = useState(false);
  const setAuth = useAuthStore((s) => s.setAuth);
  const navigate = useNavigate();

  // Step 1: Personal
  const [fullName, setFullName] = useState('');
  const [username, setUsername] = useState('');
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [country, setCountry] = useState('IN');
  const [stateRegion, setStateRegion] = useState('');
  const [preferredLanguage, setPreferredLanguage] = useState('en');

  // Step 2: Trading Experience
  const [experienceLevel, setExperienceLevel] = useState('BEGINNER');
  const [priorExperience, setPriorExperience] = useState('NEVER');
  const [preferredMarkets, setPreferredMarkets] = useState<string[]>(['NSE', 'NASDAQ']);
  const [preferredStyles, setPreferredStyles] = useState<string[]>(['SWING']);
  const [primaryGoals, setPrimaryGoals] = useState<string[]>(['Learn trading', 'Practise trading']);

  // Step 3: Optional Financial Profile (range-only)
  const [financialProfileSkipped, setFinancialProfileSkipped] = useState(false);
  const [monthlyIncomeRange, setMonthlyIncomeRange] = useState('');
  const [monthlySavingsRange, setMonthlySavingsRange] = useState('');
  const [investingExperience, setInvestingExperience] = useState('');
  const [riskTolerance, setRiskTolerance] = useState('');
  const [investmentHorizon, setInvestmentHorizon] = useState('');

  // Step 4: Virtual Trading Account
  const [initialCapital, setInitialCapital] = useState('5000000');
  const [defaultExchange, setDefaultExchange] = useState('NSE');
  const [preferredBenchmark, setPreferredBenchmark] = useState('NIFTY50');
  const [preferredOrderType, setPreferredOrderType] = useState('LIMIT');

  // Step 5: Learning Preferences
  const [preferredLearningMethods, setPreferredLearningMethods] = useState<string[]>(['Interactive charts', 'Practical simulations']);
  const [learningGoals, setLearningGoals] = useState<string[]>(['Stock market fundamentals', 'Risk management']);

  // Step 6: Security & Confirmation
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [termsAccepted, setTermsAccepted] = useState(false);
  const [privacyAccepted, setPrivacyAccepted] = useState(false);
  const [paperAck, setPaperAck] = useState(false);

  const toggleItem = (list: string[], setList: (v: string[]) => void, item: string) => {
    setList(list.includes(item) ? list.filter((i) => i !== item) : [...list, item]);
  };

  const validateStep = (s: number): string | null => {
    if (s === 0) {
      if (!fullName.trim()) return 'Full name is required.';
      if (username.trim().length < 3 || username.trim().length > 32) return 'Username must be between 3 and 32 characters.';
      if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) return 'Please enter a valid email address.';
      if (phone.trim() && !/^[0-9+\-\s()]{7,20}$/.test(phone.trim())) return 'Please enter a valid mobile number.';
    }
    if (s === 3) {
      const cap = Number(initialCapital);
      if (!Number.isFinite(cap) || cap < 10000 || cap > 100000000) {
        return 'Virtual starting capital must be between ₹10,000 and ₹10,00,00,000.';
      }
    }
    if (s === 5) {
      if (password.length < 8) return 'Password must be at least 8 characters.';
      if (password !== confirmPassword) return 'Passwords do not match.';
      if (!termsAccepted || !privacyAccepted || !paperAck) {
        return 'Please accept the Terms, Privacy Policy, and Paper-Trading-Only acknowledgement.';
      }
    }
    return null;
  };

  const nextStep = () => {
    const err = validateStep(step);
    if (err) {
      setError(err);
      return;
    }
    setError('');
    setStep((s) => Math.min(STEPS.length - 1, s + 1));
  };

  const skipFinancial = () => {
    setFinancialProfileSkipped(true);
    setMonthlyIncomeRange('');
    setMonthlySavingsRange('');
    setInvestingExperience('');
    setRiskTolerance('');
    setInvestmentHorizon('');
    setError('');
    setStep(3);
  };

  const onSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const err = validateStep(5);
    if (err) {
      setError(err);
      return;
    }
    setError('');
    setLoading(true);
    try {
      const data = await apiRequest<AuthPayload>('/auth/register', {
        method: 'POST',
        body: JSON.stringify({
          fullName: fullName.trim(),
          username: username.trim(),
          email: email.trim().toLowerCase(),
          phone: phone.trim() || null,
          country,
          stateRegion: stateRegion.trim() || null,
          preferredLanguage,
          experienceLevel,
          priorExperience,
          preferredMarkets: preferredMarkets.join(','),
          preferredStyles: preferredStyles.join(','),
          primaryGoals: primaryGoals.join(','),
          financialProfileSkipped,
          monthlyIncomeRange: financialProfileSkipped ? null : monthlyIncomeRange || null,
          monthlySavingsRange: financialProfileSkipped ? null : monthlySavingsRange || null,
          investingExperience: financialProfileSkipped ? null : investingExperience || null,
          riskTolerance: financialProfileSkipped ? null : riskTolerance || null,
          investmentHorizon: financialProfileSkipped ? null : investmentHorizon || null,
          initialCapital: Number(initialCapital),
          defaultExchange,
          preferredBenchmark,
          preferredOrderType,
          preferredLearningMethods: preferredLearningMethods.join(','),
          learningGoals: learningGoals.join(','),
          password,
          termsAccepted,
          privacyAccepted,
          paperTradingAcknowledged: paperAck,
        }),
      });
      setAuth(data.accessToken, data.refreshToken, data.user);
      navigate('/');
    } catch (err2) {
      setError(err2 instanceof Error ? err2.message : 'Registration failed');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-slate-950 p-4">
      <div className="w-full max-w-2xl rounded-xl border border-slate-800 bg-slate-900/70 p-6 shadow-2xl">
        {/* Header */}
        <div className="flex items-center justify-between gap-3 mb-5">
          <div className="flex items-center gap-3">
            <div className="h-10 w-10 rounded-lg bg-emerald-500/20 border border-emerald-500/40 flex items-center justify-center font-bold text-emerald-400">
              TX
            </div>
            <div>
              <h1 className="text-lg font-bold tracking-tight text-slate-100">Create Your TradeX Paper Account</h1>
              <p className="text-[11px] text-amber-400 flex items-center gap-1 mt-0.5">
                <ShieldCheck className="w-3.5 h-3.5" /> Educational Paper Trading • Zero Real Money
              </p>
            </div>
          </div>
          <span className="text-[11px] text-slate-400 font-medium">Step {step + 1} of {STEPS.length}</span>
        </div>

        {/* 6-Step Progress Bar */}
        <div className="grid grid-cols-6 gap-1.5 mb-6" aria-label="Registration progress">
          {STEPS.map((label, idx) => (
            <div key={label} className="space-y-1">
              <div className={`h-1.5 rounded-full transition-colors ${idx <= step ? 'bg-emerald-500' : 'bg-slate-800'}`} />
              <div className={`text-[10px] truncate text-center ${idx === step ? 'text-emerald-300 font-semibold' : 'text-slate-500'}`}>
                {idx + 1}. {label}
              </div>
            </div>
          ))}
        </div>

        {error && (
          <div role="alert" className="mb-4 p-3 rounded-lg bg-rose-500/10 border border-rose-500/30 text-rose-300 text-xs flex items-center gap-2">
            <AlertCircle className="w-4 h-4 shrink-0" /> {error}
          </div>
        )}

        <form onSubmit={onSubmit} className="space-y-4">
          {/* STEP 1 — PERSONAL INFORMATION */}
          {step === 0 && (
            <div className="space-y-3">
              <h2 className="text-sm font-semibold text-slate-200">1. Personal Information</h2>
              <p className="text-[11px] text-slate-400">No PAN, Aadhaar, passport, or bank identity information is ever requested.</p>
              <div className="grid sm:grid-cols-2 gap-3">
                <div>
                  <label htmlFor="reg-fullname" className="block text-xs text-slate-400 mb-1">Full Name *</label>
                  <input id="reg-fullname" name="fullName" type="text" autoComplete="name" value={fullName} onChange={(e) => setFullName(e.target.value)}
                    className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs text-slate-100" placeholder="Jane Trader" />
                </div>
                <div>
                  <label htmlFor="reg-username" className="block text-xs text-slate-400 mb-1">Username *</label>
                  <input id="reg-username" name="username" type="text" autoComplete="username" value={username} onChange={(e) => setUsername(e.target.value)}
                    className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs text-slate-100" placeholder="janetrader" />
                </div>
                <div>
                  <label htmlFor="reg-email" className="block text-xs text-slate-400 mb-1">Email Address *</label>
                  <input id="reg-email" name="email" type="email" autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)}
                    className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs text-slate-100" placeholder="jane@example.com" />
                </div>
                <div>
                  <label htmlFor="reg-phone" className="block text-xs text-slate-400 mb-1">Mobile Number (optional)</label>
                  <input id="reg-phone" name="phone" type="tel" autoComplete="tel" value={phone} onChange={(e) => setPhone(e.target.value)}
                    className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs text-slate-100" placeholder="+91 98765 43210" />
                </div>
                <div>
                  <label htmlFor="reg-country" className="block text-xs text-slate-400 mb-1">Country *</label>
                  <select id="reg-country" name="country" value={country} onChange={(e) => setCountry(e.target.value)}
                    className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs text-slate-100">
                    <option value="IN">India</option>
                    <option value="US">United States</option>
                    <option value="GB">United Kingdom</option>
                    <option value="SG">Singapore</option>
                    <option value="OTHER">Other</option>
                  </select>
                </div>
                <div>
                  <label htmlFor="reg-state" className="block text-xs text-slate-400 mb-1">State / Region (optional)</label>
                  <input id="reg-state" name="stateRegion" type="text" value={stateRegion} onChange={(e) => setStateRegion(e.target.value)}
                    className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs text-slate-100" placeholder="Karnataka" />
                </div>
                <div>
                  <label htmlFor="reg-lang" className="block text-xs text-slate-400 mb-1">Preferred Language</label>
                  <select id="reg-lang" name="preferredLanguage" value={preferredLanguage} onChange={(e) => setPreferredLanguage(e.target.value)}
                    className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs text-slate-100">
                    <option value="en">English</option>
                    <option value="hi">Hindi</option>
                    <option value="ta">Tamil</option>
                    <option value="kn">Kannada</option>
                  </select>
                </div>
              </div>
            </div>
          )}

          {/* STEP 2 — TRADING EXPERIENCE */}
          {step === 1 && (
            <div className="space-y-3">
              <h2 className="text-sm font-semibold text-slate-200">2. Trading Experience &amp; Goals</h2>
              <p className="text-[11px] text-slate-400">Helps personalize educational suggestions — never used for profit predictions.</p>
              <div className="grid sm:grid-cols-2 gap-3">
                <div>
                  <label htmlFor="reg-exp-lvl" className="block text-xs text-slate-400 mb-1">Experience Level</label>
                  <select id="reg-exp-lvl" name="experienceLevel" value={experienceLevel} onChange={(e) => setExperienceLevel(e.target.value)}
                    className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs text-slate-100">
                    <option value="BEGINNER">Beginner</option>
                    <option value="INTERMEDIATE">Intermediate</option>
                    <option value="ADVANCED">Advanced</option>
                  </select>
                </div>
                <div>
                  <label htmlFor="reg-prior-exp" className="block text-xs text-slate-400 mb-1">Previous Trading Experience</label>
                  <select id="reg-prior-exp" name="priorExperience" value={priorExperience} onChange={(e) => setPriorExperience(e.target.value)}
                    className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs text-slate-100">
                    <option value="NEVER">Never traded</option>
                    <option value="LT_1Y">Less than 1 year</option>
                    <option value="ONE_TO_THREE_Y">1–3 years</option>
                    <option value="GT_3Y">More than 3 years</option>
                  </select>
                </div>
              </div>
              <div>
                <div className="text-xs text-slate-400 mb-1.5">Preferred Markets</div>
                <div className="flex flex-wrap gap-2">
                  {MARKETS.map((m) => (
                    <button key={m} type="button" onClick={() => toggleItem(preferredMarkets, setPreferredMarkets, m)}
                      className={`px-3 py-1.5 rounded-lg text-xs border ${preferredMarkets.includes(m) ? 'bg-emerald-500/20 border-emerald-500/50 text-emerald-300' : 'bg-slate-950 border-slate-700 text-slate-400'}`}>
                      {m}
                    </button>
                  ))}
                </div>
              </div>
              <div>
                <div className="text-xs text-slate-400 mb-1.5">Preferred Trading Styles</div>
                <div className="flex flex-wrap gap-2">
                  {STYLES.map((s) => (
                    <button key={s} type="button" onClick={() => toggleItem(preferredStyles, setPreferredStyles, s)}
                      className={`px-2.5 py-1 rounded-lg text-[11px] border ${preferredStyles.includes(s) ? 'bg-sky-500/20 border-sky-500/50 text-sky-300' : 'bg-slate-950 border-slate-700 text-slate-400'}`}>
                      {s.replace('_', ' ')}
                    </button>
                  ))}
                </div>
              </div>
              <div>
                <div className="text-xs text-slate-400 mb-1.5">Primary Goals</div>
                <div className="flex flex-wrap gap-2">
                  {GOALS.map((g) => (
                    <button key={g} type="button" onClick={() => toggleItem(primaryGoals, setPrimaryGoals, g)}
                      className={`px-2.5 py-1 rounded-lg text-[11px] border ${primaryGoals.includes(g) ? 'bg-emerald-500/15 border-emerald-500/40 text-emerald-300' : 'bg-slate-950 border-slate-700 text-slate-400'}`}>
                      {g}
                    </button>
                  ))}
                </div>
              </div>
            </div>
          )}

          {/* STEP 3 — OPTIONAL FINANCIAL PROFILE */}
          {step === 2 && (
            <div className="space-y-3">
              <div className="flex items-start justify-between gap-2">
                <div>
                  <h2 className="text-sm font-semibold text-slate-200">3. Optional Financial Profile</h2>
                  <p className="text-[11px] text-slate-400">Completely optional ranges to contextualize learning tips. Editable or deletable anytime in Settings.</p>
                </div>
                <button type="button" onClick={skipFinancial}
                  className="px-3 py-1.5 rounded-lg border border-slate-600 text-slate-300 hover:bg-slate-800 text-xs font-medium shrink-0">
                  Skip This Step
                </button>
              </div>
              <div className="p-2.5 rounded-lg bg-slate-950 border border-slate-800 text-[11px] text-slate-400 flex items-center gap-2">
                <Lock className="w-3.5 h-3.5 text-emerald-400 shrink-0" />
                <span>TradeX never asks for exact salary, bank accounts, IFSC, UPI PIN, card numbers, OTPs, or broker credentials.</span>
              </div>
              <div className="grid sm:grid-cols-2 gap-3">
                <div>
                  <label htmlFor="reg-income" className="block text-xs text-slate-400 mb-1">Monthly Income Range</label>
                  <select id="reg-income" name="monthlyIncomeRange" value={monthlyIncomeRange} onChange={(e) => { setFinancialProfileSkipped(false); setMonthlyIncomeRange(e.target.value); }}
                    className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs text-slate-100">
                    <option value="">Prefer not to say</option>
                    <option value="BELOW_25K">Below ₹25,000</option>
                    <option value="25K_50K">₹25,000–₹50,000</option>
                    <option value="50K_100K">₹50,000–₹1,00,000</option>
                    <option value="100K_200K">₹1,00,000–₹2,00,000</option>
                    <option value="ABOVE_200K">Above ₹2,00,000</option>
                  </select>
                </div>
                <div>
                  <label htmlFor="reg-savings" className="block text-xs text-slate-400 mb-1">Monthly Savings Range</label>
                  <select id="reg-savings" name="monthlySavingsRange" value={monthlySavingsRange} onChange={(e) => { setFinancialProfileSkipped(false); setMonthlySavingsRange(e.target.value); }}
                    className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs text-slate-100">
                    <option value="">Prefer not to say</option>
                    <option value="BELOW_10K">Below ₹10,000</option>
                    <option value="10K_25K">₹10,000–₹25,000</option>
                    <option value="25K_50K">₹25,000–₹50,000</option>
                    <option value="ABOVE_50K">Above ₹50,000</option>
                  </select>
                </div>
                <div>
                  <label htmlFor="reg-inv-exp" className="block text-xs text-slate-400 mb-1">Investing Experience</label>
                  <select id="reg-inv-exp" name="investingExperience" value={investingExperience} onChange={(e) => { setFinancialProfileSkipped(false); setInvestingExperience(e.target.value); }}
                    className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs text-slate-100">
                    <option value="">Prefer not to say</option>
                    <option value="NONE">None</option>
                    <option value="BEGINNER">Beginner</option>
                    <option value="INTERMEDIATE">Intermediate</option>
                    <option value="EXPERIENCED">Experienced</option>
                  </select>
                </div>
                <div>
                  <label htmlFor="reg-risk" className="block text-xs text-slate-400 mb-1">Risk Tolerance (Educational)</label>
                  <select id="reg-risk" name="riskTolerance" value={riskTolerance} onChange={(e) => { setFinancialProfileSkipped(false); setRiskTolerance(e.target.value); }}
                    className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs text-slate-100">
                    <option value="">Prefer not to say</option>
                    <option value="LOW">Low</option>
                    <option value="MODERATE">Moderate</option>
                    <option value="HIGH">High</option>
                  </select>
                </div>
                <div>
                  <label htmlFor="reg-horizon" className="block text-xs text-slate-400 mb-1">Investment Horizon</label>
                  <select id="reg-horizon" name="investmentHorizon" value={investmentHorizon} onChange={(e) => { setFinancialProfileSkipped(false); setInvestmentHorizon(e.target.value); }}
                    className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs text-slate-100">
                    <option value="">Prefer not to say</option>
                    <option value="SHORT_TERM">Short-term</option>
                    <option value="MEDIUM_TERM">Medium-term</option>
                    <option value="LONG_TERM">Long-term</option>
                  </select>
                </div>
              </div>
            </div>
          )}

          {/* STEP 4 — VIRTUAL TRADING ACCOUNT CONFIGURATION */}
          {step === 3 && (
            <div className="space-y-3">
              <h2 className="text-sm font-semibold text-slate-200">4. Virtual Trading Account Configuration</h2>
              <p className="text-[11px] text-slate-400">Choose your opening paper-trading capital (INR). Credited exactly once via double-entry ledger.</p>
              <div className="flex flex-wrap gap-2">
                {CAPITAL_PRESETS.map((amt) => (
                  <button key={amt} type="button" onClick={() => setInitialCapital(String(amt))}
                    className={`px-3 py-1.5 rounded-lg text-xs font-medium border tabular-nums ${Number(initialCapital) === amt ? 'bg-emerald-500 text-slate-950 border-emerald-400 font-bold' : 'bg-slate-950 border-slate-700 text-slate-300'}`}>
                    {formatINR(amt).replace('.00', '')}
                  </button>
                ))}
              </div>
              <div className="grid sm:grid-cols-2 gap-3">
                <div>
                  <label htmlFor="reg-capital" className="block text-xs text-slate-400 mb-1">Custom Starting Capital (INR)</label>
                  <input id="reg-capital" name="initialCapital" type="number" min={10000} max={100000000} step={10000}
                    value={initialCapital} onChange={(e) => setInitialCapital(e.target.value)}
                    className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs text-slate-100 tabular-nums" />
                  <p className="text-[10px] text-slate-500 mt-1">Allowed range: ₹10,000 – ₹10,00,00,000</p>
                </div>
                <div>
                  <label htmlFor="reg-exchange" className="block text-xs text-slate-400 mb-1">Default Exchange</label>
                  <select id="reg-exchange" name="defaultExchange" value={defaultExchange} onChange={(e) => setDefaultExchange(e.target.value)}
                    className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs text-slate-100">
                    <option value="NSE">NSE (India)</option>
                    <option value="BSE">BSE (India)</option>
                    <option value="NASDAQ">NASDAQ (US)</option>
                    <option value="NYSE">NYSE (US)</option>
                    <option value="CRYPTO">CRYPTO (24/7)</option>
                  </select>
                </div>
                <div>
                  <label htmlFor="reg-benchmark" className="block text-xs text-slate-400 mb-1">Portfolio Benchmark</label>
                  <select id="reg-benchmark" name="preferredBenchmark" value={preferredBenchmark} onChange={(e) => setPreferredBenchmark(e.target.value)}
                    className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs text-slate-100">
                    <option value="NIFTY50">NIFTY 50</option>
                    <option value="SENSEX">SENSEX</option>
                    <option value="SPX">S&amp;P 500</option>
                    <option value="IXIC">NASDAQ Composite</option>
                  </select>
                </div>
                <div>
                  <label htmlFor="reg-order-type" className="block text-xs text-slate-400 mb-1">Preferred Order Type</label>
                  <select id="reg-order-type" name="preferredOrderType" value={preferredOrderType} onChange={(e) => setPreferredOrderType(e.target.value)}
                    className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs text-slate-100">
                    <option value="LIMIT">LIMIT</option>
                    <option value="MARKET">MARKET</option>
                    <option value="STOP_LOSS">STOP_LOSS</option>
                  </select>
                </div>
              </div>
            </div>
          )}

          {/* STEP 5 — LEARNING PREFERENCES */}
          {step === 4 && (
            <div className="space-y-3">
              <h2 className="text-sm font-semibold text-slate-200">5. Learning Preferences</h2>
              <p className="text-[11px] text-slate-400 flex items-center gap-1"><Sparkles className="w-3.5 h-3.5 text-emerald-400" /> Personalizes recommendations across existing Learning Centre modules.</p>
              <div>
                <div className="text-xs text-slate-400 mb-1.5">Preferred Learning Methods</div>
                <div className="flex flex-wrap gap-2">
                  {LEARNING_METHODS.map((m) => (
                    <button key={m} type="button" onClick={() => toggleItem(preferredLearningMethods, setPreferredLearningMethods, m)}
                      className={`px-3 py-1.5 rounded-lg text-xs border ${preferredLearningMethods.includes(m) ? 'bg-emerald-500/20 border-emerald-500/50 text-emerald-300' : 'bg-slate-950 border-slate-700 text-slate-400'}`}>
                      {m}
                    </button>
                  ))}
                </div>
              </div>
              <div>
                <div className="text-xs text-slate-400 mb-1.5">Learning Goals</div>
                <div className="flex flex-wrap gap-2">
                  {LEARNING_GOALS.map((g) => (
                    <button key={g} type="button" onClick={() => toggleItem(learningGoals, setLearningGoals, g)}
                      className={`px-2.5 py-1 rounded-lg text-[11px] border ${learningGoals.includes(g) ? 'bg-sky-500/20 border-sky-500/50 text-sky-300' : 'bg-slate-950 border-slate-700 text-slate-400'}`}>
                      {g}
                    </button>
                  ))}
                </div>
              </div>
            </div>
          )}

          {/* STEP 6 — SECURITY & CONFIRMATION */}
          {step === 5 && (
            <div className="space-y-3">
              <h2 className="text-sm font-semibold text-slate-200">6. Security &amp; Confirmation</h2>
              <div className="grid sm:grid-cols-2 gap-3">
                <div>
                  <label htmlFor="reg-password" className="block text-xs text-slate-400 mb-1">Password (min 8 chars) *</label>
                  <div className="relative">
                    <input id="reg-password" name="password" type={showPassword ? 'text' : 'password'} autoComplete="new-password"
                      value={password} onChange={(e) => setPassword(e.target.value)}
                      className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 pr-9 text-xs text-slate-100" />
                    <button type="button" onClick={() => setShowPassword((v) => !v)} aria-label={showPassword ? 'Hide password' : 'Show password'}
                      className="absolute right-2.5 top-2 text-slate-400 hover:text-slate-200">
                      {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                    </button>
                  </div>
                </div>
                <div>
                  <label htmlFor="reg-confirm-password" className="block text-xs text-slate-400 mb-1">Confirm Password *</label>
                  <input id="reg-confirm-password" name="confirmPassword" type={showPassword ? 'text' : 'password'} autoComplete="new-password"
                    value={confirmPassword} onChange={(e) => setConfirmPassword(e.target.value)}
                    className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs text-slate-100" />
                </div>
              </div>

              {/* Review Summary */}
              <div className="rounded-lg border border-slate-800 bg-slate-950 p-3 text-xs space-y-1 text-slate-300">
                <div className="font-semibold text-emerald-400 flex items-center gap-1.5 mb-1"><CheckCircle2 className="w-3.5 h-3.5" /> Account Summary</div>
                <div>Name: <strong className="text-slate-100">{fullName}</strong> ({email})</div>
                <div>Experience: <strong className="text-slate-100">{experienceLevel}</strong> • Markets: <strong className="text-slate-100">{preferredMarkets.join(', ') || 'None'}</strong></div>
                <div>Financial Profile: <strong className="text-slate-100">{financialProfileSkipped ? 'Skipped (optional)' : 'Range-only provided'}</strong></div>
                <div>Opening Virtual Capital: <strong className="text-emerald-400 tabular-nums">{formatINR(Number(initialCapital) || 0)}</strong> ({defaultExchange})</div>
              </div>

              <div className="space-y-2 text-xs text-slate-300">
                <label htmlFor="reg-terms" className="flex items-start gap-2">
                  <input id="reg-terms" name="termsAccepted" type="checkbox" checked={termsAccepted} onChange={(e) => setTermsAccepted(e.target.checked)} className="mt-0.5" />
                  <span>I accept the TradeX Terms of Service.</span>
                </label>
                <label htmlFor="reg-privacy" className="flex items-start gap-2">
                  <input id="reg-privacy" name="privacyAccepted" type="checkbox" checked={privacyAccepted} onChange={(e) => setPrivacyAccepted(e.target.checked)} className="mt-0.5" />
                  <span>I accept the Privacy Policy (optional ranges are editable/deletable anytime).</span>
                </label>
                <label htmlFor="reg-paper" className="flex items-start gap-2">
                  <input id="reg-paper" name="paperAck" type="checkbox" checked={paperAck} onChange={(e) => setPaperAck(e.target.checked)} className="mt-0.5" />
                  <span>I acknowledge TradeX is strictly a <strong>paper-trading educational platform</strong> with no real money or live broker execution.</span>
                </label>
              </div>
            </div>
          )}

          {/* Navigation Footer */}
          <div className="flex items-center justify-between pt-3 border-t border-slate-800">
            <button type="button" disabled={step === 0} onClick={() => { setError(''); setStep((s) => Math.max(0, s - 1)); }}
              className="inline-flex items-center gap-1.5 px-3 py-2 rounded-lg border border-slate-700 text-xs text-slate-300 hover:bg-slate-800 disabled:opacity-40">
              <ArrowLeft className="w-3.5 h-3.5" /> Back
            </button>

            {step < STEPS.length - 1 ? (
              <button key="next-step-btn" type="button" onClick={(e) => { e.preventDefault(); nextStep(); }}
                className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg bg-emerald-500 hover:bg-emerald-400 text-slate-950 font-semibold text-xs">
                Next <ArrowRight className="w-3.5 h-3.5" />
              </button>
            ) : (
              <button key="submit-reg-btn" type="submit" disabled={loading}
                className="inline-flex items-center gap-1.5 px-5 py-2 rounded-lg bg-emerald-500 hover:bg-emerald-400 text-slate-950 font-bold text-xs disabled:opacity-60">
                {loading ? 'Creating account...' : 'Create Paper Trading Account'}
              </button>
            )}
          </div>
        </form>

        <p className="mt-4 text-center text-xs text-slate-400">
          Already have an account?{' '}
          <Link to="/login" className="text-emerald-400 hover:underline font-medium">Sign in</Link>
        </p>
      </div>
    </div>
  );
};
