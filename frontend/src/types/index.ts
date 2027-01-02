export interface UserSummary {
  id: string;
  email: string;
  username: string;
  fullName: string;
  role: string;
}

export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
  timestamp: string;
}

export interface InstrumentView {
  id: string;
  symbol: string;
  displayName: string;
  exchangeCode: string;
  assetClassCode: string;
  currency: string;
  sector?: string;
  industry?: string;
  lastPrice: number;
  previousClose?: number;
  dayHigh?: number;
  dayLow?: number;
  changeAmount?: number;
  changePercent?: number;
  volume?: number;
  bidPrice?: number;
  askPrice?: number;
  isIndex: boolean;
  tradable: boolean;
  freshness: string;
  source: string;
  quoteTimestamp?: string;
}

export interface CandlePoint {
  time: number;
  open: number;
  high: number;
  low: number;
  close: number;
  volume: number;
}

export interface OrderRecord {
  id: string;
  orderNumber: string;
  symbol: string;
  exchangeCode: string;
  currency: string;
  side: 'BUY' | 'SELL';
  orderType: string;
  quantity: number;
  filledQuantity: number;
  remainingQuantity: number;
  limitPrice?: number;
  triggerPrice?: number;
  averageFillPrice?: number;
  reservedAmountInr: number;
  estimatedCharges: number;
  actualCharges: number;
  status: string;
  createdAt: string;
}

export interface HoldingRecord {
  id: string;
  symbol: string;
  exchangeCode: string;
  currency: string;
  quantity: number;
  reservedQuantity: number;
  avgBuyPrice: number;
  avgBuyFxRate: number;
  lastPrice: number;
  currentFxRate: number;
  investedAmount: number;
  investedAmountInr: number;
  currentValueInr: number;
  unrealizedPnlInr: number;
  realizedPnlInr: number;
  returnPct: number;
  freshness: string;
}

export interface PortfolioSummary {
  accountNumber: string;
  accountType: string;
  baseCurrency: string;
  initialCapital: number;
  availableCash: number;
  reservedCash: number;
  investedValueInr: number;
  currentHoldingsValueInr: number;
  totalEquityInr: number;
  realizedPnlInr: number;
  unrealizedPnlInr: number;
  totalPnlInr: number;
  overallReturnPct: number;
  holdingsCount: number;
}

export interface DepthLevel {
  levelIndex: number;
  price: number;
  quantity: number;
  remainingQuantity: number;
  orderCount: number;
}

export interface MarketDepthResponse {
  bookId: string;
  symbol: string;
  exchangeCode: string;
  source: string;
  liquidityTier: string;
  scenarioCode: string;
  snapshotSeq: number;
  referencePrice: number;
  bestBid: number;
  bestAsk: number;
  spread: number;
  spreadBps: number;
  bids: DepthLevel[];
  asks: DepthLevel[];
  snapshotTime: string;
  disclaimer: string;
}

export interface OrderFillRecord {
  fillId: string;
  orderId: string;
  tradeId?: string;
  orderBookId?: string;
  fillSeq: number;
  quantity: number;
  referencePrice: number;
  executablePrice: number;
  executionPrice: number;
  liquidityFlag: string;
  spreadBps: number;
  slippageBps: number;
  marketImpactBps: number;
  chargesInr: number;
  realizedPnlInr: number;
  scenarioCode: string;
  source: string;
  executedAt: string;
}

export interface OrderExecutionSummary {
  orderId: string;
  orderNumber: string;
  symbol: string;
  exchangeCode: string;
  side: string;
  orderType: string;
  status: string;
  orderedQuantity: number;
  filledQuantity: number;
  remainingQuantity: number;
  fillPct: number;
  averageFillPrice?: number;
  totalChargesInr: number;
  totalRealizedPnlInr: number;
  weightedSpreadBps: number;
  weightedSlippageBps: number;
  weightedImpactBps: number;
  fillCount: number;
  source: string;
  rejectionReason?: string;
}

export interface MarketDataProviderDto {
  code: string;
  displayName: string;
  category: string;
  assetClasses: string[];
  supportedExchanges: string[];
  dataClassification: 'LIVE' | 'DELAYED' | 'HISTORICAL' | 'SIMULATED' | string;
  enabled: boolean;
  healthStatus: 'HEALTHY' | 'DEGRADED' | 'UNAVAILABLE' | 'DISABLED' | 'UNKNOWN' | string;
  consecutiveFailures: number;
  lastSuccessAt?: string;
  lastFailureAt?: string;
  statusMessage?: string;
  rateLimitNote?: string;
}

export interface MarketMoverItem {
  symbol: string;
  displayName: string;
  exchangeCode: string;
  assetClassCode: string;
  currency: string;
  sector?: string;
  lastPrice?: number;
  previousClose?: number;
  changeAmount?: number;
  changePercent?: number;
  volume?: number;
  freshness: string;
  source: string;
  quoteTimestamp?: string;
}

export interface MarketMoversPayload {
  exchangeFilter: string;
  categoryFilter: string;
  status: string;
  totalEligible: number;
  topGainers: MarketMoverItem[];
  topLosers: MarketMoverItem[];
  volumeLeaders: MarketMoverItem[];
  highestMovement: MarketMoverItem[];
  generatedAt: string;
}

export interface MarketOverviewPayload {
  indianIndices: MarketMoverItem[];
  usIndices: MarketMoverItem[];
  cryptoSummary: MarketMoverItem[];
  sessions: Record<string, { exchangeCode: string; status: string; localTime: string; tradingAllowed: boolean }>;
  movers: MarketMoversPayload;
  generatedAt: string;
  disclaimer: string;
}

export interface InstrumentDetailPayload {
  symbol: string;
  displayName: string;
  exchangeCode: string;
  assetClassCode: string;
  currency: string;
  sector?: string;
  industry?: string;
  isIndex: boolean;
  tradable: boolean;
  lastPrice?: number;
  previousClose?: number;
  dayOpen?: number;
  dayHigh?: number;
  dayLow?: number;
  changeAmount?: number;
  changePercent?: number;
  volume?: number;
  freshness: string;
  source: string;
  providerCode: string;
  quoteTimestamp?: string;
  sessionStatus: string;
  tradingAllowed: boolean;
  depthSummary?: {
    source: string;
    liquidityTier: string;
    bestBid: number;
    bestAsk: number;
    spread: number;
    spreadBps: number;
  };
  performance: {
    status: string;
    barsAvailable: number;
    return5dPct?: number;
    return30dPct?: number;
    return90dPct?: number;
    periodHigh?: number;
    periodLow?: number;
  };
  fundamentalsStatus: string;
  candleSource: string;
  candles: CandlePoint[];
}
