import { useState } from 'react'
import { useForm, useWatch } from 'react-hook-form'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { z } from 'zod'
import { zodResolver } from '@hookform/resolvers/zod'
import axios from 'axios'
import { Plus, Trash2, Wallet } from 'lucide-react'
import { accountService } from '@/services/accountService'
import { connectorService } from '@/services/connectorService'
import type { AccountPlatform } from '@/types/api'

const accountSchema = z.object({
  platform: z.enum(['MT5', 'MT4', 'CTRADER', 'MANUAL', 'OTHER']),
  broker: z.string().min(1, 'Broker is required').max(120),
  accountLogin: z.string().min(1, 'Account login is required').max(64),
  accountPassword: z.string().optional(),
  server: z.string().min(1, 'Server is required').max(120),
  currency: z
    .string()
    .regex(/^[A-Za-z]{3,16}$/, 'Currency must be 3-16 letters (e.g. USD)'),
  initialBalance: z.coerce.number().min(0, 'Balance cannot be negative').optional(),
}).superRefine((values, context) => {
  if (values.platform === 'MT5') {
    if (!/^\d+$/.test(values.accountLogin)) {
      context.addIssue({
        code: z.ZodIssueCode.custom,
        path: ['accountLogin'],
        message: 'MT5 account login must contain digits only',
      })
    }
    if (!values.accountPassword) {
      context.addIssue({
        code: z.ZodIssueCode.custom,
        path: ['accountPassword'],
        message: 'MT5 account password is required',
      })
    }
  }
})

type AccountFormValues = z.infer<typeof accountSchema>

const PLATFORMS: AccountPlatform[] = ['MT5', 'MT4', 'CTRADER', 'MANUAL', 'OTHER']

export function AccountsPage() {
  const queryClient = useQueryClient()
  const [formError, setFormError] = useState<string | null>(null)
  const [formSuccess, setFormSuccess] = useState<string | null>(null)

  const { data: accounts = [], isLoading, error } = useQuery({
    queryKey: ['accounts'],
    queryFn: accountService.listAccounts,
  })

  const {
    register,
    control,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<AccountFormValues>({
    resolver: zodResolver(accountSchema),
    defaultValues: {
      platform: 'MT5',
      currency: 'USD',
      accountPassword: '',
      initialBalance: 0,
    },
  })
  const selectedPlatform = useWatch({ control, name: 'platform' })

  const createMutation = useMutation({
    mutationFn: async (values: AccountFormValues) => {
      const { accountPassword, ...accountRequest } = values
      const account = await accountService.createAccount(accountRequest)
      if (account.platform !== 'MT5') return account

      let registration: Awaited<ReturnType<typeof connectorService.register>> | undefined
      try {
        registration = await connectorService.register(account.id)
        await connectorService.configureLocal({
          accountId: account.id,
          accountLogin: account.accountLogin,
          server: account.server,
          broker: account.broker,
          password: accountPassword ?? '',
          token: registration.token,
        })
      } catch (error) {
        const cleanupErrors: string[] = []
        if (registration) {
          try {
            await connectorService.revoke(registration.connectionId)
          } catch {
            cleanupErrors.push('the connector registration could not be revoked')
          }
        }
        try {
          await accountService.disconnectAccount(account.id)
        } catch {
          cleanupErrors.push('the saved account could not be disconnected')
        }
        if (cleanupErrors.length > 0) {
          const message = error instanceof Error ? error.message : 'MT5 account setup failed'
          throw new Error(`${message}; cleanup also failed: ${cleanupErrors.join(', ')}`)
        }
        throw error
      }
      return account
    },
    onSuccess: (account) => {
      setFormError(null)
      setFormSuccess(
        account.platform === 'MT5'
          ? 'MT5 account connected. Sync will continue in the background on this computer.'
          : 'Trading account added.',
      )
      reset({
        platform: 'MT5',
        broker: '',
        accountLogin: '',
        accountPassword: '',
        server: '',
        currency: 'USD',
        initialBalance: 0,
      })
      void queryClient.invalidateQueries({ queryKey: ['accounts'] })
    },
    onError: (err) => {
      setFormSuccess(null)
      void queryClient.invalidateQueries({ queryKey: ['accounts'] })
      if (axios.isAxiosError(err)) {
        setFormError(err.response?.data?.error?.message ?? 'Failed to add account')
      } else {
        setFormError(err instanceof Error ? err.message : 'Failed to add account')
      }
    },
  })

  const disconnectMutation = useMutation({
    mutationFn: accountService.disconnectAccount,
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['accounts'] })
    },
  })

  const onSubmit = (values: AccountFormValues) => {
    setFormError(null)
    setFormSuccess(null)
    createMutation.mutate(values)
  }

  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <div>
        <h1 className="text-2xl font-semibold text-white">Trading Accounts</h1>
        <p className="mt-1 text-sm text-slate-400">
          Connect MT5 here after installing the local Windows companion once, or add another platform manually.
        </p>
      </div>

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="rounded-xl border border-slate-800 bg-slate-900/70 p-6">
          <h2 className="flex items-center gap-2 text-base font-medium text-white">
            <Plus className="h-4 w-4 text-emerald-400" />
            Add Trading Account
          </h2>

          {formError && (
            <div className="mt-4 rounded-lg border border-rose-500/30 bg-rose-500/10 px-3 py-2 text-xs text-rose-300">
              {formError}
            </div>
          )}
          {formSuccess && (
            <div className="mt-4 rounded-lg border border-emerald-500/30 bg-emerald-500/10 px-3 py-2 text-xs text-emerald-300">
              {formSuccess}
            </div>
          )}

          <form onSubmit={handleSubmit(onSubmit)} className="mt-4 space-y-3">
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-300">Platform</label>
              <select
                {...register('platform')}
                className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-emerald-500 focus:outline-none"
              >
                {PLATFORMS.map((p) => (
                  <option key={p} value={p}>
                    {p}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-slate-300">Broker / Company</label>
              <input
                type="text"
                {...register('broker')}
                placeholder="FundingPips"
                className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none"
              />
              {errors.broker && <p className="mt-1 text-xs text-rose-400">{errors.broker.message}</p>}
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-slate-300">Account Login</label>
              <input
                type="text"
                {...register('accountLogin')}
                placeholder="12345678"
                className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none"
              />
              {errors.accountLogin && (
                <p className="mt-1 text-xs text-rose-400">{errors.accountLogin.message}</p>
              )}
            </div>

            {selectedPlatform === 'MT5' && (
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-300">Broker Password</label>
                <input
                  type="password"
                  autoComplete="new-password"
                  {...register('accountPassword')}
                  className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-emerald-500 focus:outline-none"
                />
                {errors.accountPassword && (
                  <p className="mt-1 text-xs text-rose-400">{errors.accountPassword.message}</p>
                )}
                <p className="mt-1 text-xs text-slate-500">
                  Sent only to the local Windows companion and encrypted on this computer.
                </p>
              </div>
            )}

            <div>
              <label className="mb-1 block text-xs font-medium text-slate-300">Server</label>
              <input
                type="text"
                {...register('server')}
                placeholder="Demo-Server"
                className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none"
              />
              {errors.server && <p className="mt-1 text-xs text-rose-400">{errors.server.message}</p>}
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-300">Currency</label>
                <input
                  type="text"
                  {...register('currency')}
                  placeholder="USD"
                  className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm uppercase text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none"
                />
                {errors.currency && (
                  <p className="mt-1 text-xs text-rose-400">{errors.currency.message}</p>
                )}
              </div>

              <div>
                <label className="mb-1 block text-xs font-medium text-slate-300">Initial Balance</label>
                <input
                  type="number"
                  step="0.01"
                  {...register('initialBalance')}
                  className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-emerald-500 focus:outline-none"
                />
                {errors.initialBalance && (
                  <p className="mt-1 text-xs text-rose-400">{errors.initialBalance.message}</p>
                )}
              </div>
            </div>

            <button
              type="submit"
              disabled={createMutation.isPending}
              className="mt-2 w-full rounded-lg bg-emerald-500 px-4 py-2 text-sm font-semibold text-slate-950 transition hover:bg-emerald-400 disabled:opacity-60"
            >
              {createMutation.isPending
                ? 'Connecting...'
                : selectedPlatform === 'MT5'
                  ? 'Connect MT5 Account'
                  : 'Add Account'}
            </button>
          </form>
        </div>

        <div className="rounded-xl border border-slate-800 bg-slate-900/70 p-6 lg:col-span-2">
          <h2 className="mb-4 flex items-center gap-2 text-base font-medium text-white">
            <Wallet className="h-4 w-4 text-emerald-400" />
            Connected Accounts ({accounts.length})
          </h2>

          {isLoading ? (
            <p className="text-sm text-slate-400">Loading accounts...</p>
          ) : error ? (
            <p className="text-sm text-rose-400">Failed to load trading accounts.</p>
          ) : accounts.length === 0 ? (
            <div className="rounded-lg border border-dashed border-slate-700 p-8 text-center text-sm text-slate-400">
              No trading accounts added yet. Create your first account on the left.
            </div>
          ) : (
            <div className="space-y-3">
              {accounts.map((acc) => (
                <div
                  key={acc.id}
                  className="flex flex-wrap items-center justify-between gap-4 rounded-lg border border-slate-800 bg-slate-950/70 p-4"
                >
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="rounded bg-emerald-500/15 px-2 py-0.5 text-xs font-semibold text-emerald-400">
                        {acc.platform}
                      </span>
                      <span className="font-medium text-white">{acc.broker}</span>
                      <span className="text-xs text-slate-500">#{acc.accountLogin}</span>
                    </div>
                    <div className="mt-1 text-xs text-slate-400">
                      Server: {acc.server} · Currency: {acc.currency}
                    </div>
                  </div>

                  <div className="flex items-center gap-5">
                    <div className="text-right">
                      <div className="text-xs text-slate-400">Balance</div>
                      <div className="font-mono text-sm font-semibold text-white">
                        {acc.balance.toLocaleString(undefined, { minimumFractionDigits: 2 })} {acc.currency}
                      </div>
                    </div>

                    <button
                      type="button"
                      onClick={() => disconnectMutation.mutate(acc.id)}
                      disabled={disconnectMutation.isPending}
                      title="Disconnect account"
                      className="rounded-lg border border-slate-700 p-2 text-slate-400 transition hover:border-rose-500/40 hover:bg-rose-500/10 hover:text-rose-400"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  )
}
