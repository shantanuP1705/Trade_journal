import { apiClient } from '@/services/api'
import type { ApiResponse, DailyPnlPoint, EquityCurvePoint, OverviewResponse } from '@/types/api'

export interface AnalyticsParams {
  accountId?: number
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
}
