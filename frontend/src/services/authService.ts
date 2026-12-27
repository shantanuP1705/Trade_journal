import { apiClient, setAccessToken } from '@/services/api'
import { firebaseAuth, googleProvider } from '@/features/auth/firebase'
import { signInWithPopup, signOut } from '@firebase/auth'
import type { ApiResponse, AuthResponse, User } from '@/types/api'

export interface RegisterPayload {
  name: string
  email: string
  password: string
}

export interface LoginPayload {
  email: string
  password: string
}

export const authService = {
  async register(payload: RegisterPayload): Promise<AuthResponse> {
    const res = await apiClient.post<ApiResponse<AuthResponse>>('/auth/register', payload)
    if (!res.data.data) {
      throw new Error(res.data.error?.message ?? 'Registration failed')
    }
    setAccessToken(res.data.data.accessToken)
    return res.data.data
  },

  async login(payload: LoginPayload): Promise<AuthResponse> {
    const res = await apiClient.post<ApiResponse<AuthResponse>>('/auth/login', payload)
    if (!res.data.data) {
      throw new Error(res.data.error?.message ?? 'Login failed')
    }
    setAccessToken(res.data.data.accessToken)
    return res.data.data
  },

  async loginWithGoogle(): Promise<AuthResponse> {
    if (!firebaseAuth) {
      throw new Error('Google sign-in is not configured. Set the Firebase web app values in frontend/.env.local and restart Vite.')
    }

    const credential = await signInWithPopup(firebaseAuth, googleProvider)
    const idToken = await credential.user.getIdToken()
    const res = await apiClient.post<ApiResponse<AuthResponse>>('/auth/google', { idToken })
    if (!res.data.data) {
      throw new Error(res.data.error?.message ?? 'Google sign-in failed')
    }
    setAccessToken(res.data.data.accessToken)
    return res.data.data
  },

  async refresh(): Promise<AuthResponse | null> {
    try {
      const res = await apiClient.post<ApiResponse<AuthResponse>>('/auth/refresh')
      if (!res.data.data) {
        setAccessToken(null)
        return null
      }
      setAccessToken(res.data.data.accessToken)
      return res.data.data
    } catch {
      setAccessToken(null)
      return null
    }
  },

  async logout(): Promise<void> {
    try {
      await apiClient.post('/auth/logout')
    } finally {
      setAccessToken(null)
      if (firebaseAuth) {
        await signOut(firebaseAuth)
      }
    }
  },

  async getCurrentUser(): Promise<User> {
    const res = await apiClient.get<ApiResponse<User>>('/users/me')
    if (!res.data.data) {
      throw new Error('Failed to load user profile')
    }
    return res.data.data
  },
}
