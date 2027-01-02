import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MarketProvidersPanel } from '../components/market/MarketProvidersPanel';

vi.mock('../services/api', () => ({
  apiRequest: vi.fn(),
}));

import { apiRequest } from '../services/api';
const mockedApi = vi.mocked(apiRequest);

describe('MarketProvidersPanel (v1.3.0 Phase 1)', () => {
  beforeEach(() => {
    mockedApi.mockReset();
  });

  it('renders providers with accurate provenance and health badges', async () => {
    mockedApi.mockResolvedValueOnce([
      {
        code: 'COINBASE_PUBLIC_SPOT',
        displayName: 'Coinbase Public Spot',
        category: 'CRYPTO_SPOT',
        assetClasses: ['CRYPTO'],
        supportedExchanges: ['CRYPTO'],
        dataClassification: 'LIVE',
        enabled: true,
        healthStatus: 'HEALTHY',
        consecutiveFailures: 0,
        statusMessage: 'Last retrieval succeeded',
      },
      {
        code: 'SIMULATED_ENGINE',
        displayName: 'TradeX Simulated Equity Feed',
        category: 'EQUITY_SIMULATED',
        assetClasses: ['EQUITY', 'INDEX'],
        supportedExchanges: ['NSE', 'BSE', 'NASDAQ', 'NYSE'],
        dataClassification: 'SIMULATED',
        enabled: true,
        healthStatus: 'HEALTHY',
        consecutiveFailures: 0,
        statusMessage: 'Last retrieval succeeded',
      },
    ]);

    render(<MarketProvidersPanel />);
    await waitFor(() => {
      expect(screen.getByText('Coinbase Public Spot')).toBeInTheDocument();
    });
    expect(screen.getByText('LIVE')).toBeInTheDocument();
    expect(screen.getByText('SIMULATED')).toBeInTheDocument();
    expect(screen.getAllByText('HEALTHY')).toHaveLength(2);
  });

  it('renders empty state cleanly', async () => {
    mockedApi.mockResolvedValueOnce([]);
    render(<MarketProvidersPanel />);
    await waitFor(() => {
      expect(screen.getByText(/No market data providers registered/i)).toBeInTheDocument();
    });
  });

  it('renders error alert and retries on API failure', async () => {
    let fail = true;
    mockedApi.mockImplementation(() =>
      fail
        ? Promise.reject(new Error('Provider API unreachable'))
        : Promise.resolve([
            {
              code: 'FRANKFURTER_ECB',
              displayName: 'Frankfurter ECB FX',
              category: 'FX_REFERENCE',
              assetClasses: ['FX'],
              supportedExchanges: ['GLOBAL_FX'],
              dataClassification: 'HISTORICAL',
              enabled: true,
              healthStatus: 'UNKNOWN',
              consecutiveFailures: 0,
            },
          ])
    );

    render(<MarketProvidersPanel />);
    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('Provider API unreachable');
    });

    fail = false;
    fireEvent.click(screen.getByRole('button', { name: /Retry/i }));
    await waitFor(() => {
      expect(screen.getByText('Frankfurter ECB FX')).toBeInTheDocument();
    });
    expect(screen.getByText('HISTORICAL')).toBeInTheDocument();
    expect(screen.getByText('UNKNOWN')).toBeInTheDocument();
  });
});
