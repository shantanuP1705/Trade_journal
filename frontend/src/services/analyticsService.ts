import { apiClient } from '@/services/api'
import type {
  AdvancedAnalyticsResponse,
  AnalyticsBreakdownResponse,
  ApiResponse,
  DailyPnlPoint,
  EquityCurvePoint,
  OverviewResponse,
} from '@/types/api'

export interface AnalyticsParams {
  accountId?: number
  symbol?: string
  from?: string
  to?: string
}

export const analyticsService = {
  async getOverview(params: AnalyticsParams = {}): Promise<OverviewResponse> {
    const res = await apiClient.get<ApiResponse<OverviewResponse>>('/analytics/overview', { params })
    return res.data.data!
  },

  async getEquityCurve(params: AnalyticsParams = {}): Promise<EquityCurvePoint[]> {
    const res = await apiClient.get<ApiResponse<EquityCurvePoint[]>>('/analytics/equity-curve', { params })
    return res.data.data ?? []
  },

  async getDailyPnl(params: AnalyticsParams = {}): Promise<DailyPnlPoint[]> {
    const res = await apiClient.get<ApiResponse<DailyPnlPoint[]>>('/analytics/daily-pnl', { params })
    return res.data.data ?? []
  },

  async getAdvanced(params: AnalyticsParams = {}): Promise<AdvancedAnalyticsResponse | null> {
    const res = await apiClient.get<ApiResponse<AdvancedAnalyticsResponse>>('/analytics/advanced', { params })
    return res.data.data
  },

  async getSessions(params: AnalyticsParams = {}): Promise<AnalyticsBreakdownResponse[]> {
    const res = await apiClient.get<ApiResponse<AnalyticsBreakdownResponse[]>>('/analytics/sessions', { params })
    return res.data.data ?? []
  },

  async getSymbols(params: AnalyticsParams = {}): Promise<AnalyticsBreakdownResponse[]> {
    const res = await apiClient.get<ApiResponse<AnalyticsBreakdownResponse[]>>('/analytics/symbols', { params })
    return res.data.data ?? []
  },

  async getStrategies(params: AnalyticsParams = {}): Promise<AnalyticsBreakdownResponse[]> {
    const res = await apiClient.get<ApiResponse<AnalyticsBreakdownResponse[]>>('/analytics/strategies', { params })
    return res.data.data ?? []
  },
}
