import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { isAxiosError } from 'axios'
import { Bar, BarChart, Cell, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { accountService } from '@/services/accountService'
import { analyticsService } from '@/services/analyticsService'
import type { AnalyticsBreakdownResponse, ApiResponse } from '@/types/api'

function MetricCard({ label, value, suffix = '' }: { label: string; value: string | number; suffix?: string }) {
  return (
    <div className="rounded-xl border border-slate-800 bg-slate-900/70 p-5">
      <div className="text-xs font-medium text-slate-400">{label}</div>
      <div className="mt-2 text-2xl font-semibold text-white">{value}{suffix}</div>
    </div>
  )
}

function BreakdownTable({ title, rows }: { title: string; rows: AnalyticsBreakdownResponse[] }) {
  return (
    <section className="rounded-xl border border-slate-800 bg-slate-900/70 p-5">
      <h2 className="mb-4 text-sm font-medium text-white">{title}</h2>
      {rows.length === 0 ? (
        <p className="text-sm text-slate-500">No closed trades for this selection.</p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full min-w-[560px] text-sm">
            <thead>
              <tr className="text-left text-xs text-slate-400">
                <th className="pb-2">{title === 'Session Analysis' ? 'Session (UTC)' : title === 'Symbol Analysis' ? 'Symbol' : 'Strategy'}</th>
                <th className="pb-2">Trades</th>
                <th className="pb-2">Win rate</th>
                <th className="pb-2">Profit factor</th>
                <th className="pb-2 text-right">Net P&amp;L</th>
              </tr>
            </thead>
            <tbody>
              {rows.map((row) => (
                <tr key={row.key} className="border-t border-slate-800/50">
                  <td className="py-2 font-medium text-white">{row.key.replaceAll('_', ' ')}</td>
                  <td className="py-2 text-slate-300">{row.totalTrades}</td>
                  <td className="py-2 text-slate-300">{Number(row.winRate).toFixed(1)}%</td>
                  <td className="py-2 text-slate-300">{Number(row.profitFactor).toFixed(2)}</td>
                  <td className={`py-2 text-right font-medium ${Number(row.netProfit) >= 0 ? 'text-emerald-400' : 'text-red-400'}`}>
                    {Number(row.netProfit) >= 0 ? '+' : ''}{Number(row.netProfit).toFixed(2)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}

export function AnalyticsPage() {
  const [accountId, setAccountId] = useState<number | undefined>()
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const params = { accountId, from: from || undefined, to: to || undefined }
  const queryKey = [accountId, from, to]

  const accountsQuery = useQuery({ queryKey: ['accounts'], queryFn: accountService.listAccounts })
  const overviewQuery = useQuery({
    queryKey: ['analytics', 'overview', ...queryKey],
    queryFn: () => analyticsService.getOverview(params),
  })
  const advancedQuery = useQuery({
    queryKey: ['analytics', 'advanced', ...queryKey],
    queryFn: () => analyticsService.getAdvanced(params),
  })
  const pnlQuery = useQuery({
    queryKey: ['analytics', 'daily-pnl', ...queryKey],
    queryFn: () => analyticsService.getDailyPnl(params),
  })
  const sessionsQuery = useQuery({
    queryKey: ['analytics', 'sessions', ...queryKey],
    queryFn: () => analyticsService.getSessions(params),
  })
  const symbolsQuery = useQuery({
    queryKey: ['analytics', 'symbols', ...queryKey],
    queryFn: () => analyticsService.getSymbols(params),
  })
  const strategiesQuery = useQuery({
    queryKey: ['analytics', 'strategies', ...queryKey],
    queryFn: () => analyticsService.getStrategies(params),
  })

  const queryEntries = [
    { resource: 'overview', query: overviewQuery },
    { resource: 'advanced', query: advancedQuery },
    { resource: 'daily-pnl', query: pnlQuery },
    { resource: 'sessions', query: sessionsQuery },
    { resource: 'symbols', query: symbolsQuery },
    { resource: 'strategies', query: strategiesQuery },
  ] as const
  const failedRequest = queryEntries.find(({ query }) => query.isError)
  const failedError = failedRequest?.query.error
  const failureStatus = failedError && isAxiosError(failedError) ? failedError.response?.status : undefined
  const failureMessage = failedError && isAxiosError<ApiResponse<unknown>>(failedError)
    ? failedError.response?.data?.error?.message
    : failedError instanceof Error ? failedError.message : undefined
  const overview = overviewQuery.data
  const advanced = advancedQuery.data
  const pnlData = (pnlQuery.data ?? []).slice(-30).map((point) => ({
    date: point.date,
    pnl: Number(point.pnl),
  }))

  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold text-white">Analytics</h1>
          <p className="mt-1 text-sm text-slate-400">Performance metrics and trade breakdowns</p>
        </div>
        <div className="flex flex-wrap items-center gap-3">
          <select
            value={accountId ?? ''}
            onChange={(event) => setAccountId(event.target.value ? Number(event.target.value) : undefined)}
            className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-2 text-sm text-white focus:border-emerald-500 focus:outline-none"
            aria-label="Filter by account"
          >
            <option value="">All Accounts</option>
            {(accountsQuery.data ?? []).map((account) => (
              <option key={account.id} value={account.id}>{account.broker} #{account.accountLogin}</option>
            ))}
          </select>
          <input
            type="date"
            aria-label="From date"
            value={from}
            max={to || undefined}
            onChange={(event) => setFrom(event.target.value)}
            className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-2 text-sm text-white focus:border-emerald-500 focus:outline-none"
          />
          <input
            type="date"
            aria-label="To date"
            value={to}
            min={from || undefined}
            onChange={(event) => setTo(event.target.value)}
            className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-2 text-sm text-white focus:border-emerald-500 focus:outline-none"
          />
        </div>
      </header>

      {failedRequest && (
        <div role="alert" className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-red-900 bg-red-950/40 p-4 text-sm text-red-300">
          <span>
            Analytics request “{failedRequest.resource}” failed{failureStatus ? ` (HTTP ${failureStatus})` : ''}.
            {failureMessage ? ` ${failureMessage}` : ''}
          </span>
          <button
            type="button"
            onClick={() => void failedRequest.query.refetch()}
            className="rounded border border-red-800 px-3 py-1.5 font-medium text-red-200 hover:bg-red-900/50"
          >
            Retry
          </button>
        </div>
      )}

      <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <MetricCard label="Net P&L" value={overview ? `${Number(overview.netProfit) >= 0 ? '+' : ''}${Number(overview.netProfit).toFixed(2)}` : '—'} />
        <MetricCard label="Closed trades" value={overview?.totalTrades ?? '—'} />
        <MetricCard label="Win rate" value={overview ? Number(overview.winRate).toFixed(1) : '—'} suffix={overview ? '%' : ''} />
        <MetricCard label="Profit factor" value={overview ? Number(overview.profitFactor).toFixed(2) : '—'} />
        <MetricCard label="Expectancy / trade" value={overview ? Number(overview.expectancy).toFixed(2) : '—'} />
        <MetricCard label="Max drawdown" value={overview ? Number(overview.maxDrawdown).toFixed(2) : '—'} />
        <MetricCard label="Recovery factor" value={overview ? Number(overview.recoveryFactor).toFixed(2) : '—'} />
        <MetricCard label="Avg holding time" value={overview ? Number(overview.averageHoldingTimeHours).toFixed(1) : '—'} suffix={overview ? ' hrs' : ''} />
      </section>

      <section className="grid gap-4 lg:grid-cols-2">
        <div className="rounded-xl border border-slate-800 bg-slate-900/70 p-5">
          <h2 className="mb-4 text-sm font-medium text-white">Daily P&amp;L (last 30 days)</h2>
          {pnlData.length ? (
            <ResponsiveContainer width="100%" height={240}>
              <BarChart data={pnlData}>
                <XAxis dataKey="date" tick={{ fontSize: 10, fill: '#64748b' }} tickLine={false} axisLine={false} />
                <YAxis tick={{ fontSize: 10, fill: '#64748b' }} tickLine={false} axisLine={false} />
                <Tooltip contentStyle={{ background: '#0f172a', border: '1px solid #1e293b', borderRadius: 8, fontSize: 12 }} />
                <Bar dataKey="pnl" radius={[3, 3, 0, 0]}>
                  {pnlData.map((point) => <Cell key={point.date} fill={point.pnl >= 0 ? '#10b981' : '#f87171'} />)}
                </Bar>
              </BarChart>
            </ResponsiveContainer>
          ) : (
            <div className="flex h-[240px] items-center justify-center text-sm text-slate-500">No closed trades for this selection.</div>
          )}
        </div>
        <div className="rounded-xl border border-slate-800 bg-slate-900/70 p-5">
          <h2 className="mb-4 text-sm font-medium text-white">Risk &amp; execution</h2>
          <dl className="grid grid-cols-2 gap-4 text-sm">
            <div><dt className="text-slate-400">Longest win streak</dt><dd className="mt-1 font-semibold text-white">{advanced?.longestWinningStreak ?? '—'}</dd></div>
            <div><dt className="text-slate-400">Longest loss streak</dt><dd className="mt-1 font-semibold text-white">{advanced?.longestLosingStreak ?? '—'}</dd></div>
            <div><dt className="text-slate-400">Average MAE</dt><dd className="mt-1 font-semibold text-white">{advanced ? Number(advanced.averageMae).toFixed(2) : '—'}</dd></div>
            <div><dt className="text-slate-400">Average MFE</dt><dd className="mt-1 font-semibold text-white">{advanced ? Number(advanced.averageMfe).toFixed(2) : '—'}</dd></div>
            <div><dt className="text-slate-400">Average R-multiple</dt><dd className="mt-1 font-semibold text-white">{advanced ? Number(advanced.averageRMultiple).toFixed(2) : '—'}</dd></div>
            <div><dt className="text-slate-400">Current streak</dt><dd className="mt-1 font-semibold text-white">
              {advanced?.currentWinningStreak ? `${advanced.currentWinningStreak} wins` :
                advanced?.currentLosingStreak ? `${advanced.currentLosingStreak} losses` : '—'}
            </dd></div>
          </dl>
        </div>
      </section>

      <BreakdownTable title="Session Analysis" rows={sessionsQuery.data ?? []} />
      <BreakdownTable title="Symbol Analysis" rows={symbolsQuery.data ?? []} />
      <BreakdownTable title="Strategy Analysis" rows={strategiesQuery.data ?? []} />
    </div>
  )
}
