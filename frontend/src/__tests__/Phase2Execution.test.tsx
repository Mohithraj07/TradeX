import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { OrderBookPanel } from '../components/execution/OrderBookPanel';
import { OrderFillsModal } from '../components/execution/OrderFillsModal';

vi.mock('../services/api', () => ({
  apiRequest: vi.fn(),
}));

import { apiRequest } from '../services/api';
const mockedApi = vi.mocked(apiRequest);

describe('Phase 2 Execution Components', () => {
  beforeEach(() => {
    mockedApi.mockReset();
  });

  it('renders OrderBookPanel with SIMULATED_DEPTH badge, 5 bids/asks, spread bps, and click-to-prefill', async () => {
    const onSelectPrice = vi.fn();
    const onScenarioChange = vi.fn();
    mockedApi.mockResolvedValueOnce({
      bookId: 'book-1',
      symbol: 'RELIANCE',
      exchangeCode: 'NSE',
      source: 'SIMULATED_DEPTH',
      liquidityTier: 'HIGH',
      scenarioCode: 'NORMAL',
      snapshotSeq: 1,
      referencePrice: 2500,
      bestBid: 2499,
      bestAsk: 2501,
      spread: 2,
      spreadBps: 8,
      bids: [1, 2, 3, 4, 5].map((i) => ({
        levelIndex: i, price: 2500 - i, quantity: 100 * i, remainingQuantity: 100 * i, orderCount: 3 + i,
      })),
      asks: [1, 2, 3, 4, 5].map((i) => ({
        levelIndex: i, price: 2500 + i, quantity: 100 * i, remainingQuantity: 90 * i, orderCount: 2 + i,
      })),
      snapshotTime: new Date().toISOString(),
      disclaimer: 'Synthetic 5-level order book for paper-trading simulation only.',
    });

    render(
      <OrderBookPanel
        symbol="RELIANCE"
        exchangeCode="NSE"
        currency="INR"
        scenario="NORMAL"
        onScenarioChange={onScenarioChange}
        onSelectPrice={onSelectPrice}
      />
    );

    await waitFor(() => {
      expect(screen.getByText('SIMULATED_DEPTH')).toBeInTheDocument();
    });
    expect(screen.getByText('HIGH')).toBeInTheDocument();
    expect(screen.getByText(/8\.00 bps/)).toBeInTheDocument();

    fireEvent.click(screen.getByText(/2,501\.00/));
    expect(onSelectPrice).toHaveBeenCalledWith(2501);

    fireEvent.change(screen.getByLabelText('Execution scenario'), { target: { value: 'VOLATILE' } });
    expect(onScenarioChange).toHaveBeenCalledWith('VOLATILE');
  });

  it('renders OrderFillsModal with partial-fill progress and individual fill rows', async () => {
    mockedApi.mockImplementation((path: string) => {
      if (path.endsWith('/execution-summary')) {
        return Promise.resolve({
          orderId: 'ord-1',
          orderNumber: 'ORD-ABC12345',
          symbol: 'INFY',
          exchangeCode: 'NSE',
          side: 'BUY',
          orderType: 'MARKET',
          status: 'CANCELLED',
          orderedQuantity: 25,
          filledQuantity: 10,
          remainingQuantity: 0,
          fillPct: 40,
          averageFillPrice: 1850.5,
          totalChargesInr: 42.15,
          totalRealizedPnlInr: 0,
          weightedSpreadBps: 6.5,
          weightedSlippageBps: 8.2,
          weightedImpactBps: 4.1,
          fillCount: 2,
          source: 'SIMULATED_DEPTH',
          rejectionReason: 'Unfilled remainder cancelled due to exhausted synthetic liquidity',
        });
      }
      return Promise.resolve([
        {
          fillId: 'f1', orderId: 'ord-1', fillSeq: 1, quantity: 6,
          referencePrice: 1849, executablePrice: 1850, executionPrice: 1850.25,
          liquidityFlag: 'TAKER', spreadBps: 6.5, slippageBps: 6.7, marketImpactBps: 3.2,
          chargesInr: 25.0, realizedPnlInr: 0, scenarioCode: 'NORMAL', source: 'SIMULATED_DEPTH',
          executedAt: new Date().toISOString(),
        },
        {
          fillId: 'f2', orderId: 'ord-1', fillSeq: 2, quantity: 4,
          referencePrice: 1849, executablePrice: 1850.5, executionPrice: 1850.88,
          liquidityFlag: 'TAKER', spreadBps: 6.5, slippageBps: 10.1, marketImpactBps: 5.4,
          chargesInr: 17.15, realizedPnlInr: 0, scenarioCode: 'NORMAL', source: 'SIMULATED_DEPTH',
          executedAt: new Date().toISOString(),
        },
      ]);
    });

    const onClose = vi.fn();
    render(<OrderFillsModal orderId="ord-1" currency="INR" onClose={onClose} />);

    await waitFor(() => {
      expect(screen.getByText(/ORD-ABC12345/)).toBeInTheDocument();
    });
    expect(screen.getByText(/10 \/ 25/)).toBeInTheDocument();
    expect(screen.getByText(/exhausted synthetic liquidity/)).toBeInTheDocument();
    expect(screen.getByText(/1,850\.25/)).toBeInTheDocument();
    fireEvent.click(screen.getByLabelText('Close execution details'));
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('shows inline error alert and retries cleanly when OrderFillsModal API fails (L-3)', async () => {
    let shouldFail = true;
    mockedApi.mockImplementation((path: string) => {
      if (shouldFail) {
        return Promise.reject(new Error('Network error loading fills'));
      }
      if (path.endsWith('/execution-summary')) {
        return Promise.resolve({
          orderId: 'ord-err', orderNumber: 'ORD-RETRY1', symbol: 'TCS', exchangeCode: 'NSE',
          side: 'BUY', orderType: 'MARKET', status: 'FILLED',
          orderedQuantity: 5, filledQuantity: 5, remainingQuantity: 0, fillPct: 100,
          averageFillPrice: 4100, totalChargesInr: 12.5, totalRealizedPnlInr: 0,
          weightedSpreadBps: 4.0, weightedSlippageBps: 5.0, weightedImpactBps: 2.0,
          fillCount: 1, source: 'SIMULATED_DEPTH',
        });
      }
      return Promise.resolve([
        {
          fillId: 'fr1', orderId: 'ord-err', fillSeq: 1, quantity: 5,
          referencePrice: 4099, executablePrice: 4099.5, executionPrice: 4100,
          liquidityFlag: 'TAKER', spreadBps: 4.0, slippageBps: 5.0, marketImpactBps: 2.0,
          chargesInr: 12.5, realizedPnlInr: 0, scenarioCode: 'NORMAL', source: 'SIMULATED_DEPTH',
          executedAt: new Date().toISOString(),
        },
      ]);
    });

    render(<OrderFillsModal orderId="ord-err" currency="INR" onClose={vi.fn()} />);

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('Network error loading fills');
    });
    expect(screen.queryByText(/No fills recorded/i)).not.toBeInTheDocument();

    shouldFail = false;
    fireEvent.click(screen.getByRole('button', { name: /Retry/i }));
    await waitFor(() => {
      expect(screen.getByText(/ORD-RETRY1/)).toBeInTheDocument();
    });
  });
});
