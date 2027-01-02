import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { MarketsPage } from '../pages/MarketsPage';
import { InstrumentDetailPage } from '../pages/InstrumentDetailPage';

vi.mock('../services/api', () => ({
  apiRequest: vi.fn(),
}));

import { apiRequest } from '../services/api';
const mockedApi = vi.mocked(apiRequest);

describe('Market Intelligence UI (v1.3.0 Phase 2)', () => {
  beforeEach(() => {
    mockedApi.mockReset();
  });

  it('renders MarketsPage overview benchmarks, movers tabs, and provenance', async () => {
    mockedApi.mockImplementation((path: string) => {
      if (path === '/instruments') {
        return Promise.resolve([
          {
            id: 'i1', symbol: 'RELIANCE', displayName: 'Reliance Industries', exchangeCode: 'NSE',
            assetClassCode: 'EQUITY', currency: 'INR', sector: 'Energy', lastPrice: 1580,
            changePercent: 1.5, isIndex: false, tradable: true, freshness: 'SIMULATED', source: 'SIMULATED_ENGINE',
          },
        ]);
      }
      if (path === '/markets/overview') {
        return Promise.resolve({
          indianIndices: [
            { symbol: 'NIFTY50', displayName: 'NIFTY 50', exchangeCode: 'NSE', assetClassCode: 'INDEX', currency: 'INR', lastPrice: 24150, changePercent: 0.45, freshness: 'SIMULATED', source: 'SIMULATED_ENGINE' },
          ],
          usIndices: [
            { symbol: 'SPX', displayName: 'S&P 500', exchangeCode: 'NYSE', assetClassCode: 'INDEX', currency: 'USD', lastPrice: 5980, changePercent: -0.12, freshness: 'SIMULATED', source: 'SIMULATED_ENGINE' },
          ],
          cryptoSummary: [],
          sessions: {},
          movers: {
            exchangeFilter: 'ALL', categoryFilter: 'ALL', status: 'OK', totalEligible: 1,
            topGainers: [{ symbol: 'RELIANCE', displayName: 'Reliance', exchangeCode: 'NSE', assetClassCode: 'EQUITY', currency: 'INR', lastPrice: 1580, changePercent: 1.5, volume: 120000, freshness: 'SIMULATED', source: 'SIMULATED_ENGINE' }],
            topLosers: [{ symbol: 'TCS', displayName: 'TCS', exchangeCode: 'NSE', assetClassCode: 'EQUITY', currency: 'INR', lastPrice: 4100, changePercent: -0.8, volume: 90000, freshness: 'SIMULATED', source: 'SIMULATED_ENGINE' }],
            volumeLeaders: [],
            highestMovement: [],
            generatedAt: new Date().toISOString(),
          },
          generatedAt: new Date().toISOString(),
          disclaimer: 'Simulated equities only.',
        });
      }
      if (path.startsWith('/markets/movers')) {
        return Promise.resolve({
          exchangeFilter: 'ALL', categoryFilter: 'ALL', status: 'OK', totalEligible: 2,
          topGainers: [{ symbol: 'RELIANCE', displayName: 'Reliance', exchangeCode: 'NSE', assetClassCode: 'EQUITY', currency: 'INR', lastPrice: 1580, changePercent: 1.5, volume: 120000, freshness: 'SIMULATED', source: 'SIMULATED_ENGINE' }],
          topLosers: [{ symbol: 'TCS', displayName: 'TCS', exchangeCode: 'NSE', assetClassCode: 'EQUITY', currency: 'INR', lastPrice: 4100, changePercent: -0.8, volume: 90000, freshness: 'SIMULATED', source: 'SIMULATED_ENGINE' }],
          volumeLeaders: [],
          highestMovement: [],
          generatedAt: new Date().toISOString(),
        });
      }
      if (path === '/markets/providers') {
        return Promise.resolve([]);
      }
      return Promise.resolve([]);
    });

    render(
      <MemoryRouter>
        <MarketsPage />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('NIFTY50')).toBeInTheDocument();
      expect(screen.getByText('SPX')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /Losers/i }));
    await waitFor(() => {
      expect(screen.getByText('TCS')).toBeInTheDocument();
    });
  });

  it('renders InstrumentDetailPage error state and retries cleanly', async () => {
    let fail = true;
    mockedApi.mockImplementation(() =>
      fail
        ? Promise.reject(new Error('Instrument detail unavailable'))
        : Promise.resolve({
            symbol: 'RELIANCE', displayName: 'Reliance Industries', exchangeCode: 'NSE',
            assetClassCode: 'EQUITY', currency: 'INR', sector: 'Energy', isIndex: false, tradable: true,
            lastPrice: 1580, previousClose: 1560, dayHigh: 1590, dayLow: 1555, changeAmount: 20, changePercent: 1.28,
            freshness: 'SIMULATED', source: 'SIMULATED_ENGINE', providerCode: 'SIMULATED_ENGINE',
            sessionStatus: 'OPEN', tradingAllowed: true, fundamentalsStatus: 'UNAVAILABLE',
            candleSource: 'SIMULATED_HISTORICAL', performance: { status: 'OK', barsAvailable: 120, return5dPct: 1.2, return30dPct: 3.4, return90dPct: 7.5 },
            candles: [],
          })
    );

    render(
      <MemoryRouter initialEntries={['/markets/NSE/RELIANCE']}>
        <Routes>
          <Route path="/markets/:exchange/:symbol" element={<InstrumentDetailPage />} />
        </Routes>
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('Instrument detail unavailable');
    });
    fail = false;
    fireEvent.click(screen.getByRole('button', { name: /Retry/i }));
    await waitFor(() => {
      expect(screen.getByText('Reliance Industries')).toBeInTheDocument();
      expect(screen.getByText('UNAVAILABLE')).toBeInTheDocument();
    });
  });

  it('shows inline error alert and retries when Market Movers filter fetch fails (P2-L-1)', async () => {
    let failMovers = true;
    mockedApi.mockImplementation((path: string) => {
      if (path === '/instruments') return Promise.resolve([]);
      if (path === '/markets/providers') return Promise.resolve([]);
      if (path === '/markets/overview') {
        return Promise.resolve({
          indianIndices: [], usIndices: [], cryptoSummary: [], sessions: {},
          movers: {
            exchangeFilter: 'ALL', categoryFilter: 'ALL', status: 'OK', totalEligible: 0,
            topGainers: [], topLosers: [], volumeLeaders: [], highestMovement: [],
            generatedAt: new Date().toISOString(),
          },
          generatedAt: new Date().toISOString(),
          disclaimer: 'Simulated.',
        });
      }
      if (path.startsWith('/markets/movers')) {
        if (failMovers) return Promise.reject(new Error('Movers service unavailable'));
        return Promise.resolve({
          exchangeFilter: 'NSE', categoryFilter: 'ALL', status: 'OK', totalEligible: 1,
          topGainers: [{ symbol: 'INFY', displayName: 'Infosys', exchangeCode: 'NSE', assetClassCode: 'EQUITY', currency: 'INR', lastPrice: 1850, changePercent: 2.1, volume: 100000, freshness: 'SIMULATED', source: 'SIMULATED_ENGINE' }],
          topLosers: [], volumeLeaders: [], highestMovement: [],
          generatedAt: new Date().toISOString(),
        });
      }
      return Promise.resolve([]);
    });

    render(
      <MemoryRouter>
        <MarketsPage />
      </MemoryRouter>
    );

    fireEvent.click(screen.getByRole('button', { name: 'NSE' }));
    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('Movers service unavailable');
    });

    failMovers = false;
    fireEvent.click(screen.getByRole('button', { name: /Retry/i }));
    await waitFor(() => {
      expect(screen.getByText('INFY')).toBeInTheDocument();
    });
  });
});
