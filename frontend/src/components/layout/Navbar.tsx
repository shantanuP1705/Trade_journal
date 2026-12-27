import { LogOut, User as UserIcon } from 'lucide-react'
import { useAuth } from '@/features/auth/AuthContext'

export function Navbar() {
  const { user, logout } = useAuth()

  return (
    <header className="flex h-16 items-center justify-between border-b border-slate-800 bg-slate-900/40 px-6">
      <div className="text-sm text-slate-400">
        Welcome back, <span className="font-medium text-slate-100">{user?.name}</span>
      </div>

      <div className="flex items-center gap-4">
        <div className="flex items-center gap-2 rounded-full border border-slate-800 bg-slate-900 px-3 py-1.5 text-xs text-slate-300">
          <UserIcon className="h-3.5 w-3.5 text-emerald-400" />
          <span>{user?.email}</span>
        </div>
        <button
          type="button"
          onClick={() => void logout()}
          className="flex items-center gap-1.5 rounded-lg border border-slate-700 px-3 py-1.5 text-xs font-medium text-slate-300 transition hover:border-slate-600 hover:bg-slate-800 hover:text-white"
        >
          <LogOut className="h-3.5 w-3.5" />
          <span>Logout</span>
        </button>
      </div>
    </header>
  )
}
