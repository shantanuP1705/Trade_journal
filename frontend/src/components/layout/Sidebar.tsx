import { NavLink } from 'react-router-dom'
import { LayoutDashboard, Wallet, LineChart, BookOpen, Bot, TrendingUp } from 'lucide-react'

const navItems = [
  { to: '/dashboard', label: 'Dashboard', icon: LayoutDashboard, enabled: true },
  { to: '/accounts', label: 'Accounts', icon: Wallet, enabled: true },
  { to: '/trades', label: 'Trades', icon: LineChart, enabled: true },
  { to: '/journal', label: 'Journal (Phase 4)', icon: BookOpen, enabled: false },
  { to: '/ai', label: 'AI Chat (Phase 4)', icon: Bot, enabled: false },
]

export function Sidebar() {
  return (
    <aside className="flex w-64 flex-col border-r border-slate-800 bg-slate-900/70">
      <div className="flex h-16 items-center gap-3 border-b border-slate-800 px-6">
        <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-emerald-500/15 text-emerald-400">
          <TrendingUp className="h-5 w-5" />
        </div>
        <div>
          <div className="text-base font-semibold text-white">TradeIQ</div>
          <div className="text-[11px] text-slate-400">Phase 1 · MVP</div>
        </div>
      </div>

      <nav className="flex-1 space-y-1 p-4">
        {navItems.map((item) => {
          const Icon = item.icon
          if (!item.enabled) {
            return (
              <div
                key={item.to}
                className="flex cursor-not-allowed items-center gap-3 rounded-lg px-3 py-2 text-sm text-slate-600"
              >
                <Icon className="h-4 w-4" />
                <span>{item.label}</span>
              </div>
            )
          }

          return (
            <NavLink
              key={item.to}
              to={item.to}
              className={({ isActive }) =>
                `flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium transition ${
                  isActive
                    ? 'bg-emerald-500/15 text-emerald-400'
                    : 'text-slate-300 hover:bg-slate-800/70 hover:text-white'
                }`
              }
            >
              <Icon className="h-4 w-4" />
              <span>{item.label}</span>
            </NavLink>
          )
        })}
      </nav>
    </aside>
  )
}
