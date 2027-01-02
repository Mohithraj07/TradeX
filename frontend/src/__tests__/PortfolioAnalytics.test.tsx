import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { AnalyticsPage } from '../pages/AnalyticsPage';

vi.mock('../services/api', () => ({
  apiRequest: vi.fn(),
}));

import { apiRequest } from '../services/api';
const mockedApi = vi.mocked(apiRequest);

function mockSuccess() {
  mockedApi.mockImplementation((path: string) => {
    if (path === '/analytics/portfolio/summary') {
      return Promise.resolve({
        accountNumber: 'TX-TEST-001',
        baseCurrency: 'INR',
        initialCapitalInr: 1000000,
        totalEquityInr: 1050000,
        availableCashInr: 600000,
        reservedCashInr: 0,
        investedCostBasisInr: 400000,
        holdingsMarketValueInr: 450000,
        realizedPnlInr: 10000,
        unrealizedPnlInr: 40000,
        totalPnlInr: 50000,
        totalReturnPct: 5.0,
        totalChargesInr: 500,
        holdingsCount: 2,
        snapshotCount: 1,
        missingPriceCount: 0,
        valuationSource: 'SIMULATED_ONLY',
        freshness: 'SIMULATED',
        generatedAt: new Date().toISOString(),
        disclaimer: 'Paper-trading analytics only.',
      });
    }
    if (path.startsWith('/analytics/portfolio/history')) {
      return Promise.resolve({
        status: 'INSUFFICIENT_DATA',
        fromDate: '2026-01-01',
        toDate: '2027-01-02',
        timezone: 'Asia/Kolkata',
        pointCount: 1,
        note: 'Only 1 snapshot exists.',
        points: [],
        generatedAt: new Date().toISOString(),
      });
    }
    if (path === '/analytics/portfolio/returns') {
      return Promise.resolve({
        twrStatus: 'INSUFFICIENT_DATA',
        monthlyTwr: [],
        twrMethodology: 'Geometric linking',
        xirrStatus: 'INSUFFICIENT_DATA',
        externalCashflowCount: 1,
        xirrMethodology: 'Newton-Raphson',
        cashflowNote: 'External only',
        periodReturns: [{ period: '1M', status: 'INSUFFICIENT_DATA', reason: 'Need >= 2 snapshots' }],
        generatedAt: new Date().toISOString(),
      });
    }
    if (path === '/analytics/portfolio/allocation') {
      return Promise.resolve({
        status: 'OK',
        totalPortfolioValueInr: 1050000,
        holdingsValueInr: 450000,
        totalCashInr: 600000,
        reconciledPctSum: 100.0,
        byAssetClass: [{ key: 'CASH', label: 'Cash', marketValueInr: 600000, costBasisInr: 600000, allocationPct: 57.14, unrealizedPnlInr: 0, realizedPnlInr: 0, returnPct: 0, holdingCount: 0 }],
        bySector: [{ key: 'Energy', label: 'Energy', marketValueInr: 450000, costBasisInr: 400000, allocationPct: 42.86, unrealizedPnlInr: 50000, realizedPnlInr: 0, returnPct: 12.5, holdingCount: 1 }],
        byExchange: [{ key: 'NSE', label: 'NSE', marketValueInr: 450000, costBasisInr: 400000, allocationPct: 42.86, unrealizedPnlInr: 50000, realizedPnlInr: 0, returnPct: 12.5, holdingCount: 1 }],
        byInstrument: [{ key: 'NSE:RELIANCE', label: 'RELIANCE (NSE)', marketValueInr: 450000, costBasisInr: 400000, allocationPct: 42.86, unrealizedPnlInr: 50000, realizedPnlInr: 0, returnPct: 12.5, holdingCount: 1 }],
        note: 'Reconciles to ~100%',
        generatedAt: new Date().toISOString(),
      });
    }
    if (path === '/analytics/portfolio/attribution') {
      return Promise.resolve({
        status: 'OK',
        totalEquityBasisInr: 1000000,
        portfolioTotalPnlInr: 50000,
        attributedPnlTotalInr: 50000,
        totalChargesInr: 500,
        reconciliationDiffInr: 0,
        reconciliationNote: 'Reconciled',
        topPositiveContributors: [],
        topNegativeContributors: [],
        byInstrument: [{ key: 'NSE:RELIANCE', label: 'RELIANCE', costBasisInr: 400000, marketValueInr: 450000, unrealizedPnlInr: 50000, realizedPnlInr: 0, totalPnlInr: 50000, holdingReturnPct: 12.5, portfolioContributionPct: 5.0, portfolioWeightPct: 45.0 }],
        bySector: [{ key: 'Energy', label: 'Energy', costBasisInr: 400000, marketValueInr: 450000, unrealizedPnlInr: 50000, realizedPnlInr: 0, totalPnlInr: 50000, holdingReturnPct: 12.5, portfolioContributionPct: 5.0, portfolioWeightPct: 45.0 }],
        byExchange: [],
        byAssetClass: [],
        generatedAt: new Date().toISOString(),
      });
    }
    if (path.startsWith('/analytics/portfolio/benchmarks')) {
      return Promise.resolve({
        period: '3M',
        portfolioStatus: 'INSUFFICIENT_DATA',
        note: 'Simulated historical candles',
        portfolioSeries: [],
        benchmarks: [{ symbol: 'NIFTY50', displayName: 'NIFTY 50 Index', exchangeCode: 'NSE', currency: 'INR', source: 'SIMULATED_HISTORICAL', freshness: 'SIMULATED', status: 'OK', periodReturnPct: 2.34, points: [] }],
        generatedAt: new Date().toISOString(),
      });
    }
    if (path === '/analytics/performance') {
      return Promise.resolve({
        totalTrades: 4, closedTrades: 2, winningTrades: 1, losingTrades: 1,
        winRatePct: 50, grossProfitInr: 12000, grossLossInr: 2000, profitFactor: 6, totalChargesInr: 500,
      });
    }
    if (path === '/analytics/portfolio/snapshots/capture') {
      return Promise.resolve({ snapshotDate: '2027-01-02', created: true });
    }
    return Promise.resolve({});
  });
}

describe('Advanced Portfolio Analytics Page (v1.3.0 Phase 3)', () => {
  beforeEach(() => {
    mockedApi.mockReset();
  });

  it('renders overview, insufficient-data states, allocation tabs, attribution, benchmarks, and trading stats', async () => {
    mockSuccess();
    render(<AnalyticsPage />);

    await waitFor(() => {
      expect(screen.getByText('Portfolio Valuation (TX-TEST-001)')).toBeInTheDocument();
      expect(screen.getByText('NIFTY50')).toBeInTheDocument();
      expect(screen.getByText('RELIANCE')).toBeInTheDocument();
      expect(screen.getByText('Trading Execution Statistics')).toBeInTheDocument();
    });

    // Insufficient data badges shown honestly
    expect(screen.getAllByText('INSUFFICIENT_DATA').length).toBeGreaterThanOrEqual(2);

    // Switch Allocation tab to Sector
    const sectorButtons = screen.getAllByRole('button', { name: 'Sector' });
    fireEvent.click(sectorButtons[0]);
    expect(screen.getByText('Energy')).toBeInTheDocument();

    // Capture snapshot
    fireEvent.click(screen.getByRole('button', { name: /Capture Snapshot/i }));
    await waitFor(() => {
      expect(screen.getByText(/Snapshot captured for 2027-01-02/i)).toBeInTheDocument();
    });
  });

  it('renders error alert and retries on API failure', async () => {
    let fail = true;
    mockedApi.mockImplementation((path: string) => {
      if (fail) return Promise.reject(new Error('Analytics service down'));
      mockSuccess();
      return mockedApi(path);
    });

    render(<AnalyticsPage />);
    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('Analytics service down');
    });

    fail = false;
    fireEvent.click(screen.getByRole('button', { name: /Retry/i }));
    await waitFor(() => {
      expect(screen.getByText('Portfolio Valuation (TX-TEST-001)')).toBeInTheDocument();
    });
  });
});
