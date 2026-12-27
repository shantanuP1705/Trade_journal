import { createContext, useContext, useEffect, useState, type ReactNode } from 'react'
import { authService, type LoginPayload, type RegisterPayload } from '@/services/authService'
import type { User } from '@/types/api'

interface AuthContextValue {
  user: User | null
  isLoading: boolean
  login: (payload: LoginPayload) => Promise<void>
  loginWithGoogle: () => Promise<void>
  register: (payload: RegisterPayload) => Promise<void>
  logout: () => Promise<void>
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null)
  const [isLoading, setIsLoading] = useState(true)

  useEffect(() => {
    let active = true
    authService
      .refresh()
      .then((auth) => {
        if (active && auth) {
          setUser(auth.user)
        }
      })
      .finally(() => {
        if (active) {
          setIsLoading(false)
        }
      })
    return () => {
      active = false
    }
  }, [])

  const login = async (payload: LoginPayload) => {
    const auth = await authService.login(payload)
    setUser(auth.user)
  }

  const loginWithGoogle = async () => {
    const auth = await authService.loginWithGoogle()
    setUser(auth.user)
  }

  const register = async (payload: RegisterPayload) => {
    const auth = await authService.register(payload)
    setUser(auth.user)
  }

  const logout = async () => {
    try {
      await authService.logout()
    } finally {
      setUser(null)
    }
  }

  return (
    <AuthContext.Provider value={{ user, isLoading, login, loginWithGoogle, register, logout }}>
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext)
  if (!ctx) {
    throw new Error('useAuth must be used within AuthProvider')
  }
  return ctx
}
