import { LogOut, Bell, Menu } from 'lucide-react'
import { useAuth } from '@/features/auth/AuthContext'

export function Navbar({ onMenu }: { onMenu: () => void }) {
  const { user, logout } = useAuth()

  const initials = user?.name?.split(' ').map((part) => part[0]).join('').slice(0, 2).toUpperCase()
  return (
    <header className="topbar">
      <button type="button" className="icon-button mobile-menu" onClick={onMenu} aria-label="Open navigation"><Menu /></button>
      <div className="topbar-title">Trading workspace</div>
      <div className="topbar-actions">
        <button type="button" className="icon-button" aria-label="Notifications"><Bell /></button>
        <div className="topbar-user"><span className="sidebar-avatar">{initials || 'T'}</span><span>{user?.name}</span></div>
        <button type="button" onClick={() => void logout()} className="icon-button" aria-label="Sign out"><LogOut /></button>
      </div>
    </header>
  )
}
