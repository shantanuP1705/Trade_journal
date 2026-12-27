import { apiClient } from '@/services/api'
import type { ApiResponse, ConnectorRegisterResponse } from '@/types/api'

const LOCAL_COMPANION_URL = 'http://127.0.0.1:8765'

export interface LocalMt5Connection {
  accountId: number
  accountLogin: string
  server: string
  broker: string
  password: string
  token: string
}

export const connectorService = {
  async register(accountId: number): Promise<ConnectorRegisterResponse> {
    const response = await apiClient.post<ApiResponse<ConnectorRegisterResponse>>(
      '/connector/register',
      { accountId },
    )
    if (!response.data.data) {
      throw new Error(response.data.error?.message ?? 'Could not register the MT5 connector')
    }
    return response.data.data
  },

  async configureLocal(connection: LocalMt5Connection): Promise<void> {
    let response: Response
    try {
      response = await fetch(`${LOCAL_COMPANION_URL}/connect`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(connection),
      })
    } catch {
      throw new Error(
        'TradeIQ local MT5 companion is not reachable. Install it and configure the TradeIQ app origin, then try again.',
      )
    }

    const result = (await response.json().catch(() => null)) as { error?: string } | null
    if (!response.ok) {
      throw new Error(result?.error ?? 'The local MT5 companion could not configure this account')
    }
  },

  async revoke(connectionId: number): Promise<void> {
    await apiClient.delete(`/connector/connections/${connectionId}`)
  },
}
