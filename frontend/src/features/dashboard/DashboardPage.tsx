import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { ArrowRight, Wallet } from 'lucide-react'
import { ResponsiveContainer, AreaChart, Area, XAxis, YAxis, Tooltip, BarChart, Bar, Cell } from 'recharts'
import { accountService } from '@/services/accountService'
import { analyticsService } from '@/services/analyticsService'
import { tradeService } from '@/services/tradeService'
import { useAuth } from '@/features/auth/AuthContext'

export function DashboardPage() {
  const { user } = useAuth()
  const [accountId, setAccountId] = useState<number | undefined>()
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')

  const { data: accounts = [] } = useQuery({ queryKey: ['accounts'], queryFn: accountService.listAccounts })

  const analyticsParams = { accountId, from: from || undefined, to: to || undefined }

  const { data: overview } = useQuery({
    queryKey: ['analytics', 'overview', accountId, from, to],
    queryFn: () => analyticsService.getOverview(analyticsParams),
  })

  const { data: equityCurve = [] } = useQuery({
    queryKey: ['analytics', 'equity-curve', accountId, from, to],
    queryFn: () => analyticsService.getEquityCurve(analyticsParams),
  })

  const { data: dailyPnl = [] } = useQuery({
    queryKey: ['analytics', 'daily-pnl', accountId, from, to],
    queryFn: () => analyticsService.getDailyPnl(analyticsParams),
  })

  const { data: recentTrades } = useQuery({
    queryKey: ['trades', 'dashboard', accountId, from, to],
    queryFn: () => tradeService.listTrades({
      page: 0,
      size: 5,
      accountId,
      from: from || undefined,
      to: to || undefined,
    }),
  })

  const netProfit = Number(overview?.netProfit ?? 0)
  const winRate = Number(overview?.winRate ?? 0)
  const profitFactor = Number(overview?.profitFactor ?? 0)

  const equityData = equityCurve.map((p) => ({
    time: new Date(p.time).toLocaleDateString(),
    equity: Number(p.equity),
  }))

  const pnlData = dailyPnl.slice(-30).map((p) => ({
    date: p.date,
    pnl: Number(p.pnl),
  }))

  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold text-white">Dashboard</h1>
          <p className="mt-1 text-sm text-slate-400">Welcome back, {user?.name}</p>
        </div>
        <div className="flex items-center gap-3">
          <select
            value={accountId ?? ''}
            onChange={(e) => setAccountId(e.target.value ? Number(e.target.value) : undefined)}
            className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-2 text-sm text-white focus:border-emerald-500 focus:outline-none"
          >
            <option value="">All Accounts</option>
            {accounts.map((a) => <option key={a.id} value={a.id}>{a.broker} #{a.accountLogin}</option>)}
          </select>
          <input
            type="date"
            aria-label="From date"
            value={from}
            max={to || undefined}
            onChange={(e) => setFrom(e.target.value)}
            className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-2 text-sm text-white focus:border-emerald-500 focus:outline-none"
          />
          <input
            type="date"
            aria-label="To date"
            value={to}
            min={from || undefined}
            onChange={(e) => setTo(e.target.value)}
            className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-2 text-sm text-white focus:border-emerald-500 focus:outline-none"
          />
          <Link
            to="/accounts"
            className="inline-flex items-center gap-2 rounded-lg bg-emerald-500 px-4 py-2 text-sm font-semibold text-slate-950 hover:bg-emerald-400"
          >
            <Wallet className="h-4 w-4" />
            Accounts
            <ArrowRight className="h-4 w-4" />
          </Link>
        </div>
      </div>

      {/* Metric cards */}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-xl border border-slate-800 bg-slate-900/70 p-5">
          <div className="text-xs font-medium text-slate-400">Net P&L</div>
          <div className={`mt-2 text-2xl font-semibold ${netProfit >= 0 ? 'text-emerald-400' : 'text-red-400'}`}>
            {netProfit >= 0 ? '+' : ''}{netProfit.toFixed(2)}
          </div>
        </div>
        <div className="rounded-xl border border-slate-800 bg-slate-900/70 p-5">
          <div className="text-xs font-medium text-slate-400">Total Trades</div>
          <div className="mt-2 text-2xl font-semibold text-white">{overview?.totalTrades ?? '—'}</div>
        </div>
        <div className="rounded-xl border border-slate-800 bg-slate-900/70 p-5">
          <div className="text-xs font-medium text-slate-400">Win Rate</div>
          <div className="mt-2 text-2xl font-semibold text-white">
            {overview ? `${winRate.toFixed(1)}%` : '—'}
          </div>
        </div>
        <div className="rounded-xl border border-slate-800 bg-slate-900/70 p-5">
          <div className="text-xs font-medium text-slate-400">Profit Factor</div>
          <div className="mt-2 text-2xl font-semibold text-white">
            {overview ? profitFactor.toFixed(2) : '—'}
          </div>
        </div>
      </div>

      {/* Charts */}
      <div className="grid gap-4 lg:grid-cols-2">
        <div className="rounded-xl border border-slate-800 bg-slate-900/70 p-5">
          <div className="mb-4 text-sm font-medium text-white">Equity Curve</div>
          {equityData.length > 1 ? (
            <ResponsiveContainer width="100%" height={200}>
              <AreaChart data={equityData}>
                <defs>
                  <linearGradient id="eq" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="5%" stopColor="#10b981" stopOpacity={0.3} />
                    <stop offset="95%" stopColor="#10b981" stopOpacity={0} />
                  </linearGradient>
                </defs>
                <XAxis dataKey="time" tick={{ fontSize: 10, fill: '#64748b' }} tickLine={false} axisLine={false} />
                <YAxis tick={{ fontSize: 10, fill: '#64748b' }} tickLine={false} axisLine={false} />
                <Tooltip contentStyle={{ background: '#0f172a', border: '1px solid #1e293b', borderRadius: 8, fontSize: 12 }} />
                <Area type="monotone" dataKey="equity" stroke="#10b981" fill="url(#eq)" strokeWidth={2} dot={false} />
              </AreaChart>
            </ResponsiveContainer>
          ) : (
            <div className="flex h-[200px] items-center justify-center text-sm text-slate-500">No closed trades yet</div>
          )}
        </div>

        <div className="rounded-xl border border-slate-800 bg-slate-900/70 p-5">
          <div className="mb-4 text-sm font-medium text-white">Daily P&L (last 30 days)</div>
          {pnlData.length > 0 ? (
            <ResponsiveContainer width="100%" height={200}>
              <BarChart data={pnlData}>
                <XAxis dataKey="date" tick={{ fontSize: 10, fill: '#64748b' }} tickLine={false} axisLine={false} />
                <YAxis tick={{ fontSize: 10, fill: '#64748b' }} tickLine={false} axisLine={false} />
                <Tooltip contentStyle={{ background: '#0f172a', border: '1px solid #1e293b', borderRadius: 8, fontSize: 12 }} />
                <Bar dataKey="pnl" radius={[3, 3, 0, 0]}>
                  {pnlData.map((point) => (
                    <Cell key={point.date} fill={point.pnl >= 0 ? '#10b981' : '#f87171'} />
                  ))}
                </Bar>
              </BarChart>
            </ResponsiveContainer>
          ) : (
            <div className="flex h-[200px] items-center justify-center text-sm text-slate-500">No closed trades yet</div>
          )}
        </div>
      </div>

      {/* Recent trades */}
      <div className="rounded-xl border border-slate-800 bg-slate-900/70 p-5">
        <div className="mb-4 flex items-center justify-between">
          <div className="text-sm font-medium text-white">Recent Trades</div>
          <Link to="/trades" className="text-xs text-emerald-400 hover:text-emerald-300">View all →</Link>
        </div>
        {(recentTrades?.content ?? []).length === 0 ? (
          <p className="text-sm text-slate-500">No trades yet. <Link to="/trades" className="text-emerald-400 hover:underline">Add your first trade</Link>.</p>
        ) : (
          <table className="w-full text-sm">
            <thead>
              <tr className="text-left text-xs text-slate-400">
                <th className="pb-2">Symbol</th>
                <th className="pb-2">Side</th>
                <th className="pb-2">Volume</th>
                <th className="pb-2">Date</th>
                <th className="pb-2 text-right">Net P&L</th>
              </tr>
            </thead>
            <tbody>
              {recentTrades!.content.map((t) => (
                <tr key={t.id} className="border-t border-slate-800/50">
                  <td className="py-2 font-medium text-white">{t.symbol}</td>
                  <td className="py-2">
                    <span className={`rounded px-2 py-0.5 text-xs font-semibold ${t.side === 'BUY' ? 'bg-emerald-500/15 text-emerald-400' : 'bg-red-500/15 text-red-400'}`}>
                      {t.side}
                    </span>
                  </td>
                  <td className="py-2 text-slate-300">{t.volume}</td>
                  <td className="py-2 text-slate-400">{new Date(t.entryTime).toLocaleDateString()}</td>
                  <td className={`py-2 text-right font-medium ${Number(t.netProfit) >= 0 ? 'text-emerald-400' : 'text-red-400'}`}>
                    {Number(t.netProfit) >= 0 ? '+' : ''}{Number(t.netProfit).toFixed(2)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </div>
  )
}
