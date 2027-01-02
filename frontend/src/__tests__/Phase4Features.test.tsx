import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { RiskAnalyticsPage } from '../pages/RiskAnalyticsPage';
import { AlertsPage } from '../pages/AlertsPage';
import { NotificationsPage } from '../pages/NotificationsPage';
import { JournalPage } from '../pages/JournalPage';

vi.mock('../services/api', () => ({
  apiRequest: vi.fn(),
}));

import { apiRequest } from '../services/api';
const mockedApi = vi.mocked(apiRequest);

describe('TradeX v1.3.0 Phase 4 UI', () => {
  beforeEach(() => {
    mockedApi.mockReset();
  });

  it('renders RiskAnalyticsPage with honest insufficient-data and HHI score', async () => {
    mockedApi.mockImplementation((path: string) => {
      if (path.includes('/risk/summary')) {
        return Promise.resolve({
          period: '3M',
          dataProvenance: 'DAILY_SNAPSHOTS',
          disclaimer: 'Educational only.',
          volatility: { status: 'INSUFFICIENT_DATA', observationCount: 1, reason: 'Need 5+ returns' },
          drawdown: { status: 'INSUFFICIENT_DATA', observationCount: 1, reason: 'Need 2+ snapshots' },
          riskAdjusted: { sharpeStatus: 'INSUFFICIENT_DATA', sortinoStatus: 'INSUFFICIENT_DATA', riskFreeRateAnnualPct: 6.75, reason: 'Need 5+ returns' },
          concentration: { status: 'OK', totalPortfolioValueInr: 1000000, cashWeightPct: 100, top5HoldingsPct: 0, top10HoldingsPct: 0, hhiScore: 10000, hhiClassification: 'HIGHLY_CONCENTRATED', bySector: [], byExchange: [], note: 'Cash included.' },
          exposure: { status: 'OK', equityExposureInr: 0, equityExposurePct: 0, cryptoExposureInr: 0, cryptoExposurePct: 0, cashExposureInr: 1000000, cashExposurePct: 100, unrealizedLossExposureInr: 0, educationalWarnings: [] },
        });
      }
      return Promise.resolve({ period: '3M', note: 'Simulated', benchmarks: [] });
    });

    render(<RiskAnalyticsPage />);
    await waitFor(() => {
      expect(screen.getByText('Portfolio Risk Analytics')).toBeInTheDocument();
      expect(screen.getByText('10000')).toBeInTheDocument();
      expect(screen.getByText('HIGHLY_CONCENTRATED')).toBeInTheDocument();
    });
  });

  it('renders AlertsPage and NotificationsPage and JournalPage cleanly', async () => {
    mockedApi.mockImplementation((path: string) => {
      if (path === '/alerts') return Promise.resolve([]);
      if (path.startsWith('/alerts/history')) return Promise.resolve({ content: [] });
      if (path.startsWith('/notifications')) return Promise.resolve({ content: [] });
      if (path === '/journal') return Promise.resolve([]);
      if (path === '/journal/insights') {
        return Promise.resolve({ totalEntries: 2, reviewedEntries: 1, unreviewedEntries: 1, tradesWithJournalEntries: 1, averageRating: 4.5, linkedRealizedPnlInr: 500, disclaimer: 'Edu.' });
      }
      return Promise.resolve([]);
    });

    const { unmount } = render(<AlertsPage />);
    await waitFor(() => expect(screen.getByText('Price Alerts')).toBeInTheDocument());
    unmount();

    const r2 = render(<MemoryRouter><NotificationsPage /></MemoryRouter>);
    await waitFor(() => expect(screen.getByText('Notifications')).toBeInTheDocument());
    r2.unmount();

    render(<JournalPage />);
    await waitFor(() => expect(screen.getByText('2 / 1')).toBeInTheDocument());
  });
});
