import { NavLink } from 'react-router-dom'
import { LayoutDashboard, Wallet, LineChart, BookOpen, Bot, TrendingUp, BarChart3, Target, Settings, CircleHelp } from 'lucide-react'

const navItems = [
  { to: '/dashboard', label: 'Overview', icon: LayoutDashboard, enabled: true },
  { to: '/accounts', label: 'Accounts', icon: Wallet, enabled: true },
  { to: '/trades', label: 'Trades', icon: LineChart, enabled: true },
  { to: '/journal', label: 'Trading Journal', icon: BookOpen, enabled: false },
  { to: '/analytics', label: 'Analytics', icon: BarChart3, enabled: false },
  { to: '/strategies', label: 'Strategies', icon: Target, enabled: false },
  { to: '/ai', label: 'AI Trading Analyst', icon: Bot, enabled: false, ai: true },
]

export function Sidebar({ open = false, onClose }: { open?: boolean; onClose?: () => void }) {
  return (
    <aside className={`sidebar ${open ? 'open' : ''}`}>
      <div className="sidebar-brand">
        <span className="brand-mark"><TrendingUp /></span>
        <div><strong>TradeIQ</strong><small>Trading intelligence</small></div>
      </div>
      <nav className="sidebar-nav" onClick={onClose}>
        <p className="nav-section">WORKSPACE</p>
        {navItems.slice(0, 3).map((item) => {
          const Icon = item.icon
          return (
            <NavLink key={item.to} to={item.to} className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}>
              <Icon /><span>{item.label}</span>
            </NavLink>
          )
        })}
        <p className="nav-section">INTELLIGENCE</p>
        {navItems.slice(3).map((item) => {
          const Icon = item.icon
          return item.enabled ? (
            <NavLink key={item.to} to={item.to} className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}><Icon /><span>{item.label}</span></NavLink>
          ) : (
            <div key={item.to} className="nav-item-disabled"><Icon /><span>{item.label}</span></div>
          )
        })}
        <p className="nav-section">PREFERENCES</p>
        <div className="nav-item-disabled"><Settings /><span>Settings</span></div>
        <div className="nav-item-disabled"><CircleHelp /><span>Help &amp; Support</span></div>
      </nav>
      <div className="sidebar-profile">
        <span className="sidebar-avatar">T</span>
        <div><strong>Trader</strong><span>Personal workspace</span></div>
      </div>
    </aside>
  )
}
