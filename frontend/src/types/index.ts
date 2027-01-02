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

export interface PortfolioSummaryAnalytics {
  accountNumber: string;
  baseCurrency: string;
  initialCapitalInr: number;
  totalEquityInr: number;
  availableCashInr: number;
  reservedCashInr: number;
  investedCostBasisInr: number;
  holdingsMarketValueInr: number;
  realizedPnlInr: number;
  unrealizedPnlInr: number;
  totalPnlInr: number;
  totalReturnPct: number;
  totalChargesInr: number;
  holdingsCount: number;
  snapshotCount: number;
  missingPriceCount: number;
  valuationSource: string;
  freshness: string;
  generatedAt: string;
  disclaimer: string;
}

export interface PortfolioSnapshotPoint {
  snapshotDate: string;
  totalEquityInr: number;
  cashBalanceInr: number;
  reservedCashInr: number;
  holdingsValueInr: number;
  investedValueInr: number;
  realizedPnlInr: number;
  unrealizedPnlInr: number;
  totalPnlInr: number;
  netCashflowInr: number;
  dailyReturnPct?: number;
  valuationSource: string;
  reconstructed: boolean;
  missingPriceCount: number;
}

export interface PortfolioHistoryResponse {
  status: string;
  fromDate: string;
  toDate: string;
  timezone: string;
  pointCount: number;
  note: string;
  points: PortfolioSnapshotPoint[];
  generatedAt: string;
}

export interface PeriodReturnItem {
  period: string;
  status: string;
  startDate?: string;
  endDate?: string;
  startEquityInr?: number;
  endEquityInr?: number;
  netCashflowInr?: number;
  absolutePnlInr?: number;
  simpleReturnPct?: number;
  twrPct?: number;
  reason?: string;
}

export interface PortfolioReturnsResponse {
  twrStatus: string;
  cumulativeTwrPct?: number;
  annualizedTwrPct?: number;
  monthlyTwr: { month: string; returnPct: number; snapshotCount: number }[];
  twrMethodology: string;
  xirrStatus: string;
  xirrPct?: number;
  externalCashflowCount: number;
  xirrMethodology: string;
  cashflowNote: string;
  periodReturns: PeriodReturnItem[];
  generatedAt: string;
}

export interface AllocationBucket {
  key: string;
  label: string;
  marketValueInr: number;
  costBasisInr: number;
  allocationPct: number;
  unrealizedPnlInr: number;
  realizedPnlInr: number;
  returnPct: number;
  holdingCount: number;
}

export interface AllocationResponse {
  status: string;
  totalPortfolioValueInr: number;
  holdingsValueInr: number;
  totalCashInr: number;
  reconciledPctSum: number;
  byAssetClass: AllocationBucket[];
  byExchange: AllocationBucket[];
  bySector: AllocationBucket[];
  byInstrument: AllocationBucket[];
  note: string;
  generatedAt: string;
}

export interface AttributionItem {
  key: string;
  label: string;
  exchangeCode?: string;
  sector?: string;
  assetClassCode?: string;
  costBasisInr: number;
  marketValueInr: number;
  unrealizedPnlInr: number;
  realizedPnlInr: number;
  totalPnlInr: number;
  holdingReturnPct: number;
  portfolioContributionPct: number;
  portfolioWeightPct: number;
}

export interface AttributionResponse {
  status: string;
  totalEquityBasisInr: number;
  portfolioTotalPnlInr: number;
  attributedPnlTotalInr: number;
  totalChargesInr: number;
  reconciliationDiffInr: number;
  reconciliationNote: string;
  topPositiveContributors: AttributionItem[];
  topNegativeContributors: AttributionItem[];
  byInstrument: AttributionItem[];
  bySector: AttributionItem[];
  byExchange: AttributionItem[];
  byAssetClass: AttributionItem[];
  generatedAt: string;
}

export interface BenchmarkSeries {
  symbol: string;
  displayName: string;
  exchangeCode: string;
  currency: string;
  source: string;
  freshness: string;
  status: string;
  periodReturnPct?: number;
  reason?: string;
  points: { date: string; closePrice: number; indexedValue: number; returnPct: number }[];
}

export interface BenchmarkComparisonResponse {
  period: string;
  portfolioStatus: string;
  portfolioReturnPct?: number;
  note: string;
  portfolioSeries: { date: string; closePrice: number; indexedValue: number; returnPct: number }[];
  benchmarks: BenchmarkSeries[];
  generatedAt: string;
}
