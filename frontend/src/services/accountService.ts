import { apiClient } from '@/services/api'
import type { ApiResponse, CreateAccountRequest, TradingAccount } from '@/types/api'

export const accountService = {
  async listAccounts(): Promise<TradingAccount[]> {
    const res = await apiClient.get<ApiResponse<TradingAccount[]>>('/accounts')
    return res.data.data ?? []
  },

  async createAccount(payload: CreateAccountRequest): Promise<TradingAccount> {
    const res = await apiClient.post<ApiResponse<TradingAccount>>('/accounts', payload)
    if (!res.data.data) {
      throw new Error(res.data.error?.message ?? 'Failed to create trading account')
    }
    return res.data.data
  },

  async disconnectAccount(accountId: number): Promise<void> {
    await apiClient.delete(`/accounts/${accountId}`)
  },
}
