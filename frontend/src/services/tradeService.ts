import { apiClient } from '@/services/api'
import type { ApiResponse, PagedResponse, Trade, TradeRequest } from '@/types/api'

export interface TradeListParams {
  accountId?: number
  symbol?: string
  status?: string
  from?: string
  to?: string
  page?: number
  size?: number
}

export const tradeService = {
  async listTrades(params: TradeListParams = {}): Promise<PagedResponse<Trade>> {
    const res = await apiClient.get<ApiResponse<PagedResponse<Trade>>>('/trades', { params })
    return res.data.data!
  },

  async getTrade(id: number): Promise<Trade> {
    const res = await apiClient.get<ApiResponse<Trade>>(`/trades/${id}`)
    return res.data.data!
  },

  async createTrade(payload: TradeRequest): Promise<Trade> {
    const res = await apiClient.post<ApiResponse<Trade>>('/trades', payload)
    return res.data.data!
  },

  async updateTrade(id: number, payload: TradeRequest): Promise<Trade> {
    const res = await apiClient.put<ApiResponse<Trade>>(`/trades/${id}`, payload)
    return res.data.data!
  },

  async deleteTrade(id: number): Promise<void> {
    await apiClient.delete(`/trades/${id}`)
  },

  exportUrl(params: TradeListParams = {}): string {
    const q = new URLSearchParams()
    Object.entries(params).forEach(([k, v]) => v != null && q.set(k, String(v)))
    const base = (import.meta.env.VITE_API_BASE_URL ?? '/api/v1') as string
    return `${base}/trades/export?${q.toString()}`
  },
}
