import { useState } from 'react'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Plus, Pencil, Trash2, Download, ChevronLeft, ChevronRight } from 'lucide-react'
import { tradeService } from '@/services/tradeService'
import { accountService } from '@/services/accountService'
import type { Trade, TradeRequest } from '@/types/api'

const schema = z.object({
  accountId: z.coerce.number().min(1, 'Account required'),
  symbol: z.string().min(1, 'Symbol required').max(32),
  side: z.enum(['BUY', 'SELL']),
  volume: z.coerce.number().positive('Must be positive'),
  entryPrice: z.coerce.number().positive('Must be positive'),
  exitPrice: z.coerce.number().positive('Must be positive').optional().or(z.literal('')),
  entryTime: z.string().min(1, 'Required'),
  exitTime: z.string().optional().or(z.literal('')),
  profit: z.coerce.number().optional().or(z.literal('')),
  commission: z.coerce.number().min(0).optional().or(z.literal('')),
  swap: z.coerce.number().optional().or(z.literal('')),
  notes: z.string().max(2000).optional().or(z.literal('')),
})

type FormValues = z.infer<typeof schema>

function toRequest(v: FormValues): TradeRequest {
  return {
    accountId: v.accountId,
    symbol: v.symbol,
    side: v.side,
    volume: v.volume,
    entryPrice: v.entryPrice,
    exitPrice: v.exitPrice ? Number(v.exitPrice) : undefined,
    entryTime: new Date(v.entryTime).toISOString(),
    exitTime: v.exitTime ? new Date(v.exitTime).toISOString() : undefined,
    profit: v.profit ? Number(v.profit) : undefined,
    commission: v.commission ? Number(v.commission) : undefined,
    swap: v.swap ? Number(v.swap) : undefined,
    notes: v.notes || undefined,
  }
}

function toLocalDatetime(iso: string | null | undefined): string {
  if (!iso) return ''
  const localDate = new Date(new Date(iso).getTime() - new Date(iso).getTimezoneOffset() * 60_000)
  return localDate.toISOString().slice(0, 16)
}

function TradeModal({
  trade,
  onClose,
}: {
  trade: Trade | null
  onClose: () => void
}) {
  const qc = useQueryClient()
  const { data: accounts = [] } = useQuery({ queryKey: ['accounts'], queryFn: accountService.listAccounts })

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: trade
      ? {
          accountId: trade.accountId,
          symbol: trade.symbol,
          side: trade.side,
          volume: trade.volume,
          entryPrice: trade.entryPrice,
          exitPrice: trade.exitPrice ?? '',
          entryTime: toLocalDatetime(trade.entryTime),
          exitTime: toLocalDatetime(trade.exitTime),
          profit: trade.profit ?? '',
          commission: trade.commission ?? '',
          swap: trade.swap ?? '',
          notes: trade.notes ?? '',
        }
      : { side: 'BUY' },
  })

  const mutation = useMutation({
    mutationFn: (values: FormValues) =>
      trade
        ? tradeService.updateTrade(trade.id, toRequest(values))
        : tradeService.createTrade(toRequest(values)),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['trades'] })
      qc.invalidateQueries({ queryKey: ['analytics'] })
      onClose()
    },
  })

  const inputCls = 'w-full rounded-lg border border-slate-700 bg-slate-800 px-3 py-2 text-sm text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none'
  const errCls = 'mt-1 text-xs text-red-400'

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4">
      <div className="w-full max-w-lg rounded-xl border border-slate-700 bg-slate-900 p-6">
        <h2 className="mb-4 text-base font-semibold text-white">{trade ? 'Edit Trade' : 'Add Trade'}</h2>
        <form onSubmit={handleSubmit((v) => mutation.mutate(v))} className="space-y-3">
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="mb-1 block text-xs text-slate-400">Account</label>
              <select {...register('accountId')} className={inputCls}>
                <option value="">Select account</option>
                {accounts.map((a) => (
                  <option key={a.id} value={a.id}>{a.broker} #{a.accountLogin}</option>
                ))}
              </select>
              {errors.accountId && <p className={errCls}>{errors.accountId.message}</p>}
            </div>
            <div>
              <label className="mb-1 block text-xs text-slate-400">Symbol</label>
              <input {...register('symbol')} placeholder="EURUSD" className={inputCls} />
              {errors.symbol && <p className={errCls}>{errors.symbol.message}</p>}
            </div>
          </div>

          <div className="grid grid-cols-3 gap-3">
            <div>
              <label className="mb-1 block text-xs text-slate-400">Side</label>
              <select {...register('side')} className={inputCls}>
                <option value="BUY">BUY</option>
                <option value="SELL">SELL</option>
              </select>
            </div>
            <div>
              <label className="mb-1 block text-xs text-slate-400">Volume</label>
              <input {...register('volume')} type="number" step="0.01" placeholder="0.10" className={inputCls} />
              {errors.volume && <p className={errCls}>{errors.volume.message}</p>}
            </div>
            <div>
              <label className="mb-1 block text-xs text-slate-400">Profit</label>
              <input {...register('profit')} type="number" step="0.01" placeholder="0.00" className={inputCls} />
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="mb-1 block text-xs text-slate-400">Entry Price</label>
              <input {...register('entryPrice')} type="number" step="any" className={inputCls} />
              {errors.entryPrice && <p className={errCls}>{errors.entryPrice.message}</p>}
            </div>
            <div>
              <label className="mb-1 block text-xs text-slate-400">Exit Price</label>
              <input {...register('exitPrice')} type="number" step="any" className={inputCls} />
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="mb-1 block text-xs text-slate-400">Entry Time</label>
              <input {...register('entryTime')} type="datetime-local" className={inputCls} />
              {errors.entryTime && <p className={errCls}>{errors.entryTime.message}</p>}
            </div>
            <div>
              <label className="mb-1 block text-xs text-slate-400">Exit Time</label>
              <input {...register('exitTime')} type="datetime-local" className={inputCls} />
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="mb-1 block text-xs text-slate-400">Commission</label>
              <input {...register('commission')} type="number" step="0.01" placeholder="0.00" className={inputCls} />
            </div>
            <div>
              <label className="mb-1 block text-xs text-slate-400">Swap</label>
              <input {...register('swap')} type="number" step="0.01" placeholder="0.00" className={inputCls} />
            </div>
          </div>

          <div>
            <label className="mb-1 block text-xs text-slate-400">Notes</label>
            <textarea {...register('notes')} rows={2} className={inputCls} />
          </div>

          {mutation.isError && (
            <p className="text-xs text-red-400">Failed to save trade. Check your inputs.</p>
          )}

          <div className="flex justify-end gap-3 pt-1">
            <button type="button" onClick={onClose} className="rounded-lg px-4 py-2 text-sm text-slate-400 hover:text-white">
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSubmitting || mutation.isPending}
              className="rounded-lg bg-emerald-500 px-4 py-2 text-sm font-semibold text-slate-950 hover:bg-emerald-400 disabled:opacity-50"
            >
              {mutation.isPending ? 'Saving…' : 'Save'}
            </button>
          </div>
        </form>
      </div>
    </div>
  )
}

export function TradesPage() {
  const qc = useQueryClient()
  const [page, setPage] = useState(0)
  const [symbol, setSymbol] = useState('')
  const [accountId, setAccountId] = useState<number | undefined>()
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState<Trade | null>(null)

  const { data: accounts = [] } = useQuery({ queryKey: ['accounts'], queryFn: accountService.listAccounts })

  const { data, isLoading, isError } = useQuery({
    queryKey: ['trades', page, symbol, accountId, from, to],
    queryFn: () => tradeService.listTrades({ page, size: 20, symbol: symbol || undefined, accountId, from: from || undefined, to: to || undefined }),
  })

  const deleteMutation = useMutation({
    mutationFn: tradeService.deleteTrade,
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['trades'] })
      qc.invalidateQueries({ queryKey: ['analytics'] })
    },
  })

  const trades = data?.content ?? []
  const totalPages = data?.totalPages ?? 0

  function openAdd() { setEditing(null); setModalOpen(true) }
  function openEdit(t: Trade) { setEditing(t); setModalOpen(true) }
  function closeModal() { setModalOpen(false); setEditing(null) }

  const inputCls = 'rounded-lg border border-slate-700 bg-slate-800 px-3 py-2 text-sm text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none'

  return (
    <div className="mx-auto max-w-7xl space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="text-2xl font-semibold text-white">Trades</h1>
        <div className="flex gap-2">
          <a
            href={tradeService.exportUrl({ accountId, symbol: symbol || undefined, from: from || undefined, to: to || undefined })}
            className="inline-flex items-center gap-2 rounded-lg border border-slate-700 px-3 py-2 text-sm text-slate-300 hover:text-white"
          >
            <Download className="h-4 w-4" /> Export CSV
          </a>
          <button
            onClick={openAdd}
            className="inline-flex items-center gap-2 rounded-lg bg-emerald-500 px-4 py-2 text-sm font-semibold text-slate-950 hover:bg-emerald-400"
          >
            <Plus className="h-4 w-4" /> Add Trade
          </button>
        </div>
      </div>

      {/* Filters */}
      <div className="flex flex-wrap gap-3">
        <select
          value={accountId ?? ''}
          onChange={(e) => { setAccountId(e.target.value ? Number(e.target.value) : undefined); setPage(0) }}
          className={inputCls}
        >
          <option value="">All Accounts</option>
          {accounts.map((a) => <option key={a.id} value={a.id}>{a.broker} #{a.accountLogin}</option>)}
        </select>
        <input
          value={symbol}
          onChange={(e) => { setSymbol(e.target.value); setPage(0) }}
          placeholder="Symbol"
          className={`${inputCls} w-32`}
        />
        <input type="date" value={from} onChange={(e) => { setFrom(e.target.value); setPage(0) }} className={inputCls} />
        <input type="date" value={to} onChange={(e) => { setTo(e.target.value); setPage(0) }} className={inputCls} />
      </div>

      {/* Table */}
      <div className="overflow-x-auto rounded-xl border border-slate-800">
        <table className="w-full text-sm">
          <thead>
            <tr className="border-b border-slate-800 text-left text-xs text-slate-400">
              <th className="px-4 py-3">Symbol</th>
              <th className="px-4 py-3">Side</th>
              <th className="px-4 py-3">Volume</th>
              <th className="px-4 py-3">Entry</th>
              <th className="px-4 py-3">Exit</th>
              <th className="px-4 py-3">Entry Time</th>
              <th className="px-4 py-3">Net P&L</th>
              <th className="px-4 py-3">Account</th>
              <th className="px-4 py-3"></th>
            </tr>
          </thead>
          <tbody>
            {isLoading && (
              <tr><td colSpan={9} className="px-4 py-8 text-center text-slate-500">Loading…</td></tr>
            )}
            {isError && (
              <tr><td colSpan={9} className="px-4 py-8 text-center text-red-400">Failed to load trades. Please try again.</td></tr>
            )}
            {!isLoading && !isError && trades.length === 0 && (
              <tr><td colSpan={9} className="px-4 py-8 text-center text-slate-500">No trades found. Add your first trade.</td></tr>
            )}
            {trades.map((t) => (
              <tr key={t.id} className="border-b border-slate-800/50 hover:bg-slate-800/30">
                <td className="px-4 py-3 font-medium text-white">{t.symbol}</td>
                <td className="px-4 py-3">
                  <span className={`rounded px-2 py-0.5 text-xs font-semibold ${t.side === 'BUY' ? 'bg-emerald-500/15 text-emerald-400' : 'bg-red-500/15 text-red-400'}`}>
                    {t.side}
                  </span>
                </td>
                <td className="px-4 py-3 text-slate-300">{t.volume}</td>
                <td className="px-4 py-3 text-slate-300">{t.entryPrice}</td>
                <td className="px-4 py-3 text-slate-300">{t.exitPrice ?? '—'}</td>
                <td className="px-4 py-3 text-slate-400">{new Date(t.entryTime).toLocaleDateString()}</td>
                <td className={`px-4 py-3 font-medium ${Number(t.netProfit) >= 0 ? 'text-emerald-400' : 'text-red-400'}`}>
                  {Number(t.netProfit) >= 0 ? '+' : ''}{Number(t.netProfit).toFixed(2)}
                </td>
                <td className="px-4 py-3 text-slate-400 text-xs">{t.accountLabel}</td>
                <td className="px-4 py-3">
                  <div className="flex gap-2">
                    <button onClick={() => openEdit(t)} className="text-slate-400 hover:text-white">
                      <Pencil className="h-4 w-4" />
                    </button>
                    <button
                      onClick={() => { if (confirm('Delete this trade?')) deleteMutation.mutate(t.id) }}
                      className="text-slate-400 hover:text-red-400"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {/* Pagination */}
      {totalPages > 1 && (
        <div className="flex items-center justify-between text-sm text-slate-400">
          <span>Page {page + 1} of {totalPages} · {data?.totalElements} trades</span>
          <div className="flex gap-2">
            <button disabled={page === 0} onClick={() => setPage(p => p - 1)} className="rounded p-1 hover:text-white disabled:opacity-30">
              <ChevronLeft className="h-4 w-4" />
            </button>
            <button disabled={page >= totalPages - 1} onClick={() => setPage(p => p + 1)} className="rounded p-1 hover:text-white disabled:opacity-30">
              <ChevronRight className="h-4 w-4" />
            </button>
          </div>
        </div>
      )}

      {modalOpen && <TradeModal trade={editing} onClose={closeModal} />}
    </div>
  )
}
