import { describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { formatINR, formatPct, formatPrice, freshnessBadgeClass } from '../utils/format';
import { LoginPage } from '../pages/LoginPage';
import { HoldingsPage } from '../pages/HoldingsPage';
import { RiskCalculatorPage } from '../pages/RiskCalculatorPage';
import { CoachPage } from '../pages/CoachPage';
import { HeatmapPage } from '../pages/HeatmapPage';
import { CalendarPage } from '../pages/CalendarPage';
import { WatchlistsPage } from '../pages/WatchlistsPage';
import { OrdersPage } from '../pages/OrdersPage';
import { LearningPage } from '../pages/LearningPage';
import { SafeMarkdown } from '../components/learning/SafeMarkdown';
import { DashboardPage } from '../pages/DashboardPage';
import { TradingTerminalPage } from '../pages/TradingTerminalPage';
import { RegisterPage } from '../pages/RegisterPage';
import { apiRequest } from '../services/api';
import { useAuthStore } from '../store/useAuthStore';

function mockFetch(handler: (url: string, init?: RequestInit) => unknown) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      const payload = handler(url, init);
      return {
        ok: true,
        status: 200,
        json: async () => ({ success: true, message: 'OK', data: payload, timestamp: new Date().toISOString() }),
      } as Response;
    })
  );
}

describe('TradeX Formatting & Freshness Helpers', () => {
  it('formats INR, USD, percentages, and distinguishes LIVE vs SIMULATED badges', () => {
    expect(formatINR(5000000)).toContain('50,00,000.00');
    expect(formatPrice(248.5, 'USD')).toBe('$248.50');
    expect(formatPct(2.5)).toBe('+2.50%');
    expect(formatPct(-1.25)).toBe('-1.25%');
    expect(freshnessBadgeClass('LIVE')).toContain('emerald');
    expect(freshnessBadgeClass('SIMULATED')).toContain('indigo');
    expect(freshnessBadgeClass('DAILY_REFERENCE')).toContain('amber');
    expect(freshnessBadgeClass('SIMULATED')).not.toBe(freshnessBadgeClass('LIVE'));
  });
});

describe('Authentication Flow', () => {
  it('submits credentials and shows server error message on failure', async () => {
    const user = userEvent.setup();
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => ({
        ok: false,
        status: 401,
        json: async () => ({ success: false, message: 'Invalid credentials', data: null }),
      }))
    );

    render(
      <MemoryRouter>
        <LoginPage />
      </MemoryRouter>
    );

    await user.type(screen.getByPlaceholderText('trader@example.com'), 'alice@tradex.local');
    await user.type(screen.getByPlaceholderText('••••••••'), 'WrongPass!');
    await user.click(screen.getByRole('button', { name: /sign in/i }));

    expect(await screen.findByText('Invalid credentials')).toBeInTheDocument();
  });
});

describe('Portfolio & Holdings', () => {
  it('renders multi-currency holdings with INR valuation and SIMULATED tag', async () => {
    mockFetch((url) => {
      if (url.endsWith('/portfolio')) {
        return {
          accountNumber: 'TX-1234',
          accountType: 'PAPER',
          baseCurrency: 'INR',
          initialCapital: 5000000,
          availableCash: 4700000,
          reservedCash: 0,
          investedValueInr: 300000,
          currentHoldingsValueInr: 320000,
          totalEquityInr: 5020000,
          realizedPnlInr: 0,
          unrealizedPnlInr: 20000,
          totalPnlInr: 20000,
          overallReturnPct: 0.4,
          holdingsCount: 1,
        };
      }
      return [
        {
          id: 'h1',
          symbol: 'AAPL',
          exchangeCode: 'NASDAQ',
          currency: 'USD',
          quantity: 10,
          reservedQuantity: 0,
          avgBuyPrice: 240,
          avgBuyFxRate: 84.5,
          lastPrice: 250,
          currentFxRate: 84.5,
          investedAmount: 2400,
          investedAmountInr: 202800,
          currentValueInr: 211250,
          unrealizedPnlInr: 8450,
          realizedPnlInr: 0,
          returnPct: 4.17,
          freshness: 'SIMULATED',
        },
      ];
    });

    render(<HoldingsPage />);
    expect(await screen.findByText('AAPL')).toBeInTheDocument();
    expect(screen.getByText('SIMULATED')).toBeInTheDocument();
    expect(screen.getByText(/\$250\.00/)).toBeInTheDocument();
  });
});

describe('Orders Cancellation', () => {
  it('displays open orders and invokes cancel endpoint', async () => {
    const user = userEvent.setup();
    const calls: string[] = [];
    mockFetch((url) => {
      calls.push(url);
      if (url.includes('/cancel')) return {};
      return [
        {
          id: 'ord-1',
          orderNumber: 'ORD-001',
          symbol: 'TCS',
          exchangeCode: 'NSE',
          currency: 'INR',
          side: 'BUY',
          orderType: 'LIMIT',
          quantity: 5,
          filledQuantity: 0,
          remainingQuantity: 5,
          limitPrice: 3800,
          reservedAmountInr: 19000,
          estimatedCharges: 22,
          actualCharges: 0,
          status: 'OPEN',
          createdAt: new Date().toISOString(),
        },
      ];
    });

    render(<OrdersPage />);
    const cancelBtn = await screen.findByRole('button', { name: 'Cancel' });
    await user.click(cancelBtn);
    await waitFor(() => expect(calls.some((c) => c.endsWith('/orders/ord-1/cancel'))).toBe(true));
  });
});

describe('Advanced Learning Modules', () => {
  it('calculates position size via RiskCalculatorPage', async () => {
    const user = userEvent.setup();
    mockFetch(() => ({
      riskPerShare: 40,
      rewardPerShare: 100,
      maxCapitalAtRisk: 50000,
      recommendedQuantity: 1250,
      positionValue: 1606250,
      riskRewardRatio: 2.5,
      riskMovePercent: 3.11,
      rewardMovePercent: 7.78,
      estimatedCharges: 1900,
      chargesNote: 'Simulated educational estimate only.',
    }));

    render(<RiskCalculatorPage />);
    await user.click(screen.getByRole('button', { name: /calculate position size/i }));
    expect(await screen.findByText('1250')).toBeInTheDocument();
    expect(screen.getByText('1 : 2.5')).toBeInTheDocument();
  });

  it('renders Performance Coach insights and disclaimer', async () => {
    mockFetch(() => ({
      engine: 'LOCAL_RULE_BASED_COACH',
      disclaimer: 'Educational analysis only — not financial advice.',
      insights: [{ severity: 'WARNING', title: 'High Capital Exposure', message: 'Reduce exposure.' }],
    }));

    render(<CoachPage />);
    expect(await screen.findByText('High Capital Exposure')).toBeInTheDocument();
    expect(screen.getByText(/Educational analysis only/i)).toBeInTheDocument();
  });

  it('renders Heatmap tiles and filters by exchange', async () => {
    const user = userEvent.setup();
    const seen: string[] = [];
    mockFetch((url) => {
      seen.push(url);
      return [
        {
          symbol: 'RELIANCE',
          name: 'Reliance Industries',
          exchangeCode: 'NSE',
          sector: 'Energy',
          currency: 'INR',
          lastPrice: 1285,
          changePercent: 1.8,
          freshness: 'SIMULATED',
        },
      ];
    });

    render(
      <MemoryRouter>
        <HeatmapPage />
      </MemoryRouter>
    );
    expect(await screen.findByText('RELIANCE')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'CRYPTO' }));
    await waitFor(() => expect(seen.some((u) => u.includes('exchange=CRYPTO'))).toBe(true));
  });

  it('renders Economic Calendar with explicit UNAVAILABLE markers', async () => {
    mockFetch(() => ({
      notice: 'Only verified public schedule dates are shown.',
      events: [
        {
          eventName: 'RBI Monetary Policy Committee Meeting',
          country: 'India',
          category: 'CENTRAL_BANK',
          importance: 'HIGH',
          actualValue: 'UNAVAILABLE',
          forecastValue: 'UNAVAILABLE',
          previousValue: 'UNAVAILABLE',
          source: 'RBI Public Calendar',
        },
      ],
    }));

    render(<CalendarPage />);
    expect(await screen.findByText('RBI Monetary Policy Committee Meeting')).toBeInTheDocument();
    expect(screen.getAllByText('UNAVAILABLE').length).toBeGreaterThanOrEqual(2);
  });

  it('creates a custom watchlist', async () => {
    const user = userEvent.setup();
    const postCalls: string[] = [];
    mockFetch((url, init) => {
      if (init?.method === 'POST') {
        postCalls.push(String(init.body));
        return { id: 'wl-1', name: 'US Tech', items: [] };
      }
      return [];
    });

    render(
      <MemoryRouter>
        <WatchlistsPage />
      </MemoryRouter>
    );
    await user.type(screen.getByPlaceholderText('New watchlist name...'), 'US Tech');
    await user.click(screen.getByRole('button', { name: /create/i }));
    await waitFor(() => expect(postCalls.some((b) => b.includes('US Tech'))).toBe(true));
  });

  it('renders formatted Markdown in SafeMarkdown without raw ## markers', () => {
    render(<SafeMarkdown content={'## Heading Text\n\n**Bold Word**\n\n- Bullet Item\n- Nested **`0.05%`** rate\n- [Official Link](https://www.nseindia.in/)'} />);
    expect(screen.getByRole('heading', { name: 'Heading Text' })).toBeInTheDocument();
    expect(screen.getByText('Bold Word').tagName).toBe('STRONG');
    expect(screen.getByText('Bullet Item')).toBeInTheDocument();
    expect(screen.getByText('0.05%').tagName).toBe('CODE');
    expect(screen.getByRole('link', { name: 'Official Link' })).toHaveAttribute('href', 'https://www.nseindia.in/');
    expect(screen.queryByText(/## Heading Text/)).not.toBeInTheDocument();
    expect(screen.queryByText(/`0\.05%`/)).not.toBeInTheDocument();
    expect(screen.queryByText(/\*\*/)).not.toBeInTheDocument();
  });

  it('renders inline Markdown in SafeMarkdown for lesson introduction and riskWarnings', () => {
    render(
      <div>
        <SafeMarkdown content="Effective **1 April 2026**, **STT** on futures is **`0.05%`**." />
        <ul>
          <li>
            <SafeMarkdown content="**Effective Date: 2026-04-01.** Educational guide only." inline />
          </li>
        </ul>
      </div>
    );
    expect(screen.getByText('1 April 2026').tagName).toBe('STRONG');
    expect(screen.getByText('0.05%').tagName).toBe('CODE');
    expect(screen.getByText('Effective Date: 2026-04-01.').tagName).toBe('STRONG');
    expect(screen.queryByText(/\*\*/)).not.toBeInTheDocument();
    expect(screen.queryByText(/`/)).not.toBeInTheDocument();
  });

  it('loads Learning Academy tracks and filters by search query', async () => {
    const user = userEvent.setup();
    mockFetch((url) => {
      if (url.includes('/learning/overview')) {
        return {
          totalTracks: 2, coreTracks: 1, specialTracks: 1, totalLessons: 8, totalQuestions: 16,
          totalSources: 16, completedLessons: 1, overallProgressPct: 13, enrolledTracks: 1,
          bookmarkedLessons: 0, passedQuizzes: 1, totalQuizAttempts: 1, streakDays: 1,
          continueLearning: [], recentlyCompleted: [], recommendedTracks: [], achievements: [],
          certificateDisclaimer: 'Educational only.',
        };
      }
      if (url.includes('/learning/tracks')) {
        return [
          {
            id: 't1', slug: 'personal-finance', trackNumber: 1, title: 'Personal Finance Foundations',
            description: 'Budgeting and compounding.', trackType: 'CORE', difficulty: 'BEGINNER',
            estimatedHours: 2.5, prerequisites: 'None', lessonCount: 6, questionCount: 12,
            completedCount: 1, progressPct: 17, enrolled: true, examPassed: false, certificateEligible: false,
          },
          {
            id: 't2', slug: 'indian-taxation-charges', trackNumber: 17, title: 'Special Topic B: Indian Taxation & Charges',
            description: 'STCG, LTCG, and STT.', trackType: 'SPECIAL', difficulty: 'INTERMEDIATE',
            estimatedHours: 2.0, prerequisites: 'Track 3', lessonCount: 2, questionCount: 4,
            completedCount: 0, progressPct: 0, enrolled: false, examPassed: false, certificateEligible: false,
          },
        ];
      }
      return [];
    });

    render(
      <MemoryRouter>
        <LearningPage />
      </MemoryRouter>
    );

    expect(await screen.findByText('Personal Finance Foundations')).toBeInTheDocument();
    expect(screen.getByText('Special Topic B: Indian Taxation & Charges')).toBeInTheDocument();

    await user.type(screen.getByLabelText(/Search learning tracks/i), 'Taxation');
    expect(screen.getByText('Special Topic B: Indian Taxation & Charges')).toBeInTheDocument();
    expect(screen.queryByText('Personal Finance Foundations')).not.toBeInTheDocument();
  });
});

describe('Session Expiration & Single-Flight Refresh', () => {
  it('refreshes expired token once for concurrent 401 requests and retries original calls', async () => {
    useAuthStore.getState().setAuth('old-access', 'old-refresh', {
      id: 'u1', email: 'a@b.com', username: 'alice', fullName: 'Alice', role: 'USER',
    });
    let refreshCount = 0;

    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input);
        const auth = (init?.headers as Record<string, string> | undefined)?.['Authorization'];
        if (url.endsWith('/auth/refresh')) {
          refreshCount += 1;
          await new Promise((r) => setTimeout(r, 20));
          return {
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              message: 'OK',
              data: {
                accessToken: 'new-access',
                refreshToken: 'new-refresh',
                user: { id: 'u1', email: 'a@b.com', username: 'alice', fullName: 'Alice', role: 'USER' },
              },
            }),
          } as Response;
        }
        if (auth === 'Bearer old-access') {
          return { ok: false, status: 401, json: async () => ({ success: false, message: 'Expired' }) } as Response;
        }
        return { ok: true, status: 200, json: async () => ({ success: true, message: 'OK', data: { ok: url } }) } as Response;
      })
    );

    const [r1, r2] = await Promise.all([
      apiRequest<{ ok: string }>('/portfolio'),
      apiRequest<{ ok: string }>('/orders'),
    ]);
    expect(refreshCount).toBe(1);
    expect(r1.ok).toContain('/portfolio');
    expect(r2.ok).toContain('/orders');
    expect(localStorage.getItem('tradex_access_token')).toBe('new-access');
    expect(localStorage.getItem('tradex_refresh_token')).toBe('new-refresh');
  });

  it('clears auth state without infinite loop when refresh token is expired', async () => {
    useAuthStore.getState().setAuth('old-access', 'expired-refresh', {
      id: 'u1', email: 'a@b.com', username: 'alice', fullName: 'Alice', role: 'USER',
    });
    let calls = 0;

    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: RequestInfo | URL) => {
        calls += 1;
        const url = String(input);
        return {
          ok: false,
          status: 401,
          json: async () => ({ success: false, message: url.includes('refresh') ? 'Refresh expired' : 'Expired' }),
        } as Response;
      })
    );

    await expect(apiRequest('/portfolio')).rejects.toThrow(/Session expired/i);
    expect(calls).toBe(2); // 1 original + 1 refresh attempt (no loop)
    expect(useAuthStore.getState().token).toBeNull();
    expect(localStorage.getItem('tradex_access_token')).toBeNull();
  });

  it('never displays fabricated ₹0.00 balance on Dashboard when account load fails', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => ({
        ok: false,
        status: 500,
        json: async () => ({ success: false, message: 'Service unavailable' }),
      }))
    );

    render(
      <MemoryRouter>
        <DashboardPage />
      </MemoryRouter>
    );

    expect(await screen.findByText('Service unavailable')).toBeInTheDocument();
    expect(screen.queryByText(/₹0\.00/)).not.toBeInTheDocument();
  });
});

describe('Trading Terminal Search Accessibility', () => {
  it('exposes accessible label, id, name, and autocomplete on symbol search input', async () => {
    mockFetch((url) => {
      if (url.includes('/market/candles')) return { symbol: 'RELIANCE', exchangeCode: 'NSE', source: 'SIMULATED', candles: [] };
      if (url.endsWith('/portfolio')) return { accountNumber: 'TX-1', accountType: 'PAPER', baseCurrency: 'INR', initialCapital: 5000000, availableCash: 5000000, reservedCash: 0, investedValueInr: 0, currentHoldingsValueInr: 0, totalEquityInr: 5000000, realizedPnlInr: 0, unrealizedPnlInr: 0, totalPnlInr: 0, overallReturnPct: 0, holdingsCount: 0 };
      return [];
    });

    render(
      <MemoryRouter>
        <TradingTerminalPage />
      </MemoryRouter>
    );

    const searchInput = await screen.findByLabelText('Search instrument symbol');
    expect(searchInput).toHaveAttribute('id', 'terminal-symbol-search');
    expect(searchInput).toHaveAttribute('name', 'symbolSearch');
    expect(searchInput).toHaveAttribute('type', 'search');
    expect(searchInput).toHaveAttribute('autocomplete', 'off');
  });
});

describe('QA Defect Closure Regression Tests (DEF-001 to DEF-004)', () => {
  it('DEF-001: toggles dark/light html class and persists theme in localStorage', () => {
    document.documentElement.classList.remove('light', 'dark');
    useAuthStore.setState({ theme: 'dark' });
    useAuthStore.getState().toggleTheme();
    expect(useAuthStore.getState().theme).toBe('light');
    expect(document.documentElement.classList.contains('light')).toBe(true);
    expect(localStorage.getItem('tradex_theme')).toBe('light');
    useAuthStore.getState().toggleTheme();
    expect(useAuthStore.getState().theme).toBe('dark');
    expect(document.documentElement.classList.contains('dark')).toBe(true);
    expect(localStorage.getItem('tradex_theme')).toBe('dark');
  });

  it('DEF-002: uses lg:grid-cols-5 so tablet 768px does not clip session badges', async () => {
    mockFetch((url) => {
      if (url.endsWith('/markets/status')) {
        return { NASDAQ: { status: 'OPEN', localTime: '10:00:00', timezone: 'America/New_York' } };
      }
      if (url.endsWith('/portfolio')) {
        return { accountNumber: 'TX-1', accountType: 'PAPER', baseCurrency: 'INR', initialCapital: 5000000, availableCash: 5000000, reservedCash: 0, investedValueInr: 0, currentHoldingsValueInr: 0, totalEquityInr: 5000000, realizedPnlInr: 0, unrealizedPnlInr: 0, totalPnlInr: 0, overallReturnPct: 0, holdingsCount: 0 };
      }
      return [];
    });

    const { container } = render(
      <MemoryRouter>
        <DashboardPage />
      </MemoryRouter>
    );
    await screen.findByText('NASDAQ');
    expect(container.querySelector('.lg\\:grid-cols-5')).not.toBeNull();
  });

  it('DEF-003: formats Risk Calculator monetary values in USD when NASDAQ is selected', async () => {
    const user = userEvent.setup();
    mockFetch(() => ({
      riskPerShare: 5,
      rewardPerShare: 15,
      maxCapitalAtRisk: 1000,
      recommendedQuantity: 200,
      positionValue: 50000,
      riskRewardRatio: 3,
      riskMovePercent: 2,
      rewardMovePercent: 6,
      estimatedCharges: 1.4,
      chargesNote: 'Simulated educational estimate only.',
    }));

    render(<RiskCalculatorPage />);
    await user.selectOptions(screen.getByLabelText('Exchange'), 'NASDAQ');
    await user.click(screen.getByRole('button', { name: /calculate position size/i }));
    expect(await screen.findByText('$50,000.00')).toBeInTheDocument();
    expect(screen.getByText('$1.40')).toBeInTheDocument();
    expect(screen.getByText('Calculation Results (USD)')).toBeInTheDocument();
  });

  it('DEF-004: exposes accessible aria-label on Watchlists delete button', async () => {
    mockFetch(() => [{ id: 'wl-1', name: 'QA Bluechips', items: [] }]);
    render(
      <MemoryRouter>
        <WatchlistsPage />
      </MemoryRouter>
    );
    expect(await screen.findByRole('button', { name: 'Delete watchlist QA Bluechips' })).toBeInTheDocument();
  });
});

describe('v1.1.0 Guided 6-Step Onboarding & Redesigned Login', () => {
  it('toggles password visibility and forgot-password panel on LoginPage', async () => {
    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <LoginPage />
      </MemoryRouter>
    );
    const pwInput = screen.getByLabelText('Password');
    expect(pwInput).toHaveAttribute('type', 'password');
    await user.click(screen.getByRole('button', { name: 'Show password' }));
    expect(pwInput).toHaveAttribute('type', 'text');
    await user.click(screen.getByRole('button', { name: 'Forgot password?' }));
    expect(screen.getByText(/zero-cost mode/i)).toBeInTheDocument();
  });

  it('navigates all 6 onboarding steps, skips financial profile, and selects capital preset', async () => {
    const user = userEvent.setup();
    let sentBody = '';
    mockFetch((url, init) => {
      if (url.endsWith('/auth/register')) {
        sentBody = String(init?.body || '');
        return {
          accessToken: 'acc', refreshToken: 'ref',
          user: { id: 'u1', email: 'new@tradex.local', username: 'newtrader', fullName: 'New Trader', role: 'USER' },
        };
      }
      return {};
    });

    render(
      <MemoryRouter>
        <RegisterPage />
      </MemoryRouter>
    );

    // Step 1
    await user.type(screen.getByLabelText(/Full Name/i), 'New Trader');
    await user.type(screen.getByLabelText(/Username/i), 'newtrader');
    await user.type(screen.getByLabelText(/Email Address/i), 'new@tradex.local');
    await user.click(screen.getByRole('button', { name: /Next/i }));

    // Step 2
    expect(await screen.findByText(/2\. Trading Experience/i)).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /Next/i }));

    // Step 3 — Skip optional financial profile
    expect(await screen.findByText(/3\. Optional Financial Profile/i)).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /Skip This Step/i }));

    // Step 4 — Select ₹10,00,000 preset
    expect(await screen.findByText(/4\. Virtual Trading Account/i)).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /10,00,000/ }));
    await user.click(screen.getByRole('button', { name: /Next/i }));

    // Step 5 — Learning preferences
    expect(await screen.findByText(/5\. Learning Preferences/i)).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /Next/i }));

    // Step 6 — Password + Confirm + Acknowledgements
    expect(await screen.findByText(/6\. Security & Confirmation/i)).toBeInTheDocument();
    await user.type(screen.getByLabelText(/^Password/i), 'StrongPass123!');
    await user.type(screen.getByLabelText(/Confirm Password/i), 'StrongPass123!');
    await user.click(screen.getByLabelText(/Terms of Service/i));
    await user.click(screen.getByLabelText(/Privacy Policy/i));
    await user.click(screen.getByLabelText(/paper-trading educational platform/i));
    await user.click(screen.getByRole('button', { name: /Create Paper Trading Account/i }));

    await waitFor(() => expect(sentBody).toContain('"financialProfileSkipped":true'));
    expect(sentBody).toContain('"initialCapital":1000000');
  });
});
