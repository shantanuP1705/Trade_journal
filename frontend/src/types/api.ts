export interface ApiErrorDetail {
  code: string
  message: string
  details?: Record<string, string>
}

export interface ApiResponse<T> {
  success: boolean
  data: T | null
  error: ApiErrorDetail | null
  timestamp: string
}

export interface User {
  id: number
  name: string
  email: string
  role: 'USER' | 'ADMIN'
  createdAt: string
}

export interface AuthResponse {
  accessToken: string
  tokenType: string
  expiresIn: number
  user: User
}

export type AccountPlatform = 'MT5' | 'MT4' | 'CTRADER' | 'MANUAL' | 'OTHER'
export type AccountStatus = 'ACTIVE' | 'DISCONNECTED'

export interface TradingAccount {
  id: number
  platform: AccountPlatform
  broker: string
  accountLogin: string
  server: string
  currency: string
  balance: number
  equity: number
  status: AccountStatus
  createdAt: string
  updatedAt: string
}

export interface CreateAccountRequest {
  platform: AccountPlatform
  broker: string
  accountLogin: string
  server: string
  currency: string
  initialBalance?: number
}

export interface ConnectorRegisterResponse {
  connectionId: number
  token: string
  accountId: number
  accountLogin: string
  server: string
}

export interface PagedResponse<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export type TradeSide = 'BUY' | 'SELL'
export type TradeStatus = 'OPEN' | 'CLOSED'
export type TradeSource = 'MANUAL' | 'CSV' | 'MT5'

export interface Trade {
  id: number
  accountId: number
  accountLabel: string
  symbol: string
  side: TradeSide
  status: TradeStatus
  source: TradeSource
  volume: number
  entryPrice: number
  exitPrice: number | null
  entryTime: string
  exitTime: string | null
  profit: number
  commission: number
  swap: number
  netProfit: number
  notes: string | null
  strategy: string | null
  mae: number | null
  mfe: number | null
  rMultiple: number | null
  createdAt: string
  updatedAt: string
}

export interface TradeRequest {
  accountId: number
  symbol: string
  side: TradeSide
  volume: number
  entryPrice: number
  exitPrice?: number
  entryTime: string
  exitTime?: string
  profit?: number
  commission?: number
  swap?: number
  notes?: string
  strategy?: string
  mae?: number
  mfe?: number
  rMultiple?: number
}

export interface OverviewResponse {
  totalTrades: number
  winningTrades: number
  losingTrades: number
  breakevenTrades: number
  winRate: number
  netProfit: number
  grossProfit: number
  grossLoss: number
  profitFactor: number
  averageWin: number
  averageLoss: number
  expectancy: number
  maxDrawdown: number
  recoveryFactor: number
  longestWinningStreak: number
  longestLosingStreak: number
  averageHoldingTimeHours: number
  averageMae: number
  averageMfe: number
  averageRMultiple: number
}

export interface EquityCurvePoint {
  time: string
  equity: number
}

export interface DailyPnlPoint {
  date: string
  pnl: number
  tradeCount: number
}

export interface AdvancedAnalyticsResponse {
  expectancy: number
  maxDrawdown: number
  recoveryFactor: number
  longestWinningStreak: number
  longestLosingStreak: number
  currentWinningStreak: number
  currentLosingStreak: number
  averageHoldingTimeHours: number
  averageMae: number
  averageMfe: number
  averageRMultiple: number
  winRate: number
  profitFactor: number
}

export interface AnalyticsBreakdownResponse {
  key: string
  totalTrades: number
  winningTrades: number
  losingTrades: number
  breakevenTrades: number
  winRate: number
  netProfit: number
  profitFactor: number
  expectancy: number
  maxDrawdown: number
  averageHoldingTimeHours: number
}
