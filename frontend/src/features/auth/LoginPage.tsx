import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link, useNavigate } from 'react-router-dom'
import { z } from 'zod'
import { zodResolver } from '@hookform/resolvers/zod'
import axios from 'axios'
import { BarChart3, Eye, EyeOff, LockKeyhole, Sparkles, TrendingUp } from 'lucide-react'
import { useAuth } from '@/features/auth/AuthContext'
import { firebaseAuth } from '@/features/auth/firebase'

const loginSchema = z.object({
  email: z.string().email('Enter a valid email address'),
  password: z.string().min(1, 'Password is required'),
})

type LoginFormValues = z.infer<typeof loginSchema>

export function LoginPage() {
  const { login, loginWithGoogle } = useAuth()
  const navigate = useNavigate()
  const [serverError, setServerError] = useState<string | null>(null)
  const [isGoogleSigningIn, setIsGoogleSigningIn] = useState(false)
  const [showPassword, setShowPassword] = useState(false)
  const [rememberMe, setRememberMe] = useState(true)

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<LoginFormValues>({
    resolver: zodResolver(loginSchema),
  })

  const onSubmit = async (values: LoginFormValues) => {
    setServerError(null)
    try {
      await login(values)
      navigate('/dashboard', { replace: true })
    } catch (err) {
      if (axios.isAxiosError(err)) {
        setServerError(err.response?.data?.error?.message ?? 'Invalid email or password')
      } else {
        setServerError('Unable to sign in right now')
      }
    }
  }

  const onGoogleSignIn = async () => {
    setServerError(null)
    setIsGoogleSigningIn(true)
    try {
      await loginWithGoogle()
      navigate('/dashboard', { replace: true })
    } catch (err) {
      if (axios.isAxiosError(err)) {
        setServerError(err.response?.data?.error?.message ?? 'Unable to sign in with Google')
      } else if (err instanceof Error) {
        setServerError(err.message)
      } else {
        setServerError('Unable to sign in with Google')
      }
    } finally {
      setIsGoogleSigningIn(false)
    }
  }

  return (
    <main className="auth-shell">
      <section className="auth-showcase">
        <div className="auth-brand">
          <span className="brand-mark"><TrendingUp /></span>
          <span>TradeIQ</span>
        </div>
        <div className="showcase-copy">
          <span className="eyebrow"><Sparkles /> AI-POWERED TRADING JOURNAL</span>
          <h1>Trade smarter.<br />Track better.</h1>
          <p>Your trading performance, journal, and AI insights in one place.</p>
        </div>
        <div className="preview-card">
          <div className="preview-top">
            <div><span>Net P&amp;L</span><strong>+$1,245.80</strong></div>
            <span className="preview-change">+12.5%</span>
          </div>
          <div className="preview-chart" aria-hidden="true">
            <svg viewBox="0 0 520 160" preserveAspectRatio="none">
              <defs><linearGradient id="previewFill" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor="#3B82F6" stopOpacity=".28"/><stop offset="1" stopColor="#3B82F6" stopOpacity="0"/></linearGradient></defs>
              <path d="M0 128 C65 118,82 132,130 104 S210 116,260 78 S345 92,390 51 S470 65,520 24 L520 160 L0 160 Z" fill="url(#previewFill)" />
              <path d="M0 128 C65 118,82 132,130 104 S210 116,260 78 S345 92,390 51 S470 65,520 24" fill="none" stroke="#60A5FA" strokeWidth="3" />
            </svg>
          </div>
        </div>
        <div className="feature-list">
          <span><BarChart3 /> Performance analytics</span>
          <span><LockKeyhole /> Smart journaling</span>
          <span><Sparkles /> AI trading insights</span>
        </div>
      </section>

      <section className="auth-panel">
        <div className="auth-card">
          <h2>Welcome back</h2>
          <p className="auth-subtitle">Sign in to continue to TradeIQ</p>

          <button type="button" onClick={onGoogleSignIn} disabled={isGoogleSigningIn || !firebaseAuth} className="google-button">
            <span className="google-g" aria-hidden="true">G</span>
            {isGoogleSigningIn ? 'Connecting to Google...' : 'Continue with Google'}
          </button>
          {!firebaseAuth && <p className="firebase-warning">Google sign-in is not configured. Add the Firebase web values and restart Vite.</p>}

          <div className="auth-divider"><span>OR</span></div>
          {serverError && <div className="auth-error">{serverError}</div>}

          <form onSubmit={handleSubmit(onSubmit)} className="auth-form">
            <label>Email address
              <input type="email" {...register('email')} placeholder="trader@example.com" />
              {errors.email && <span className="field-error">{errors.email.message}</span>}
            </label>
            <label>Password
              <div className="password-field">
                <input type={showPassword ? 'text' : 'password'} {...register('password')} placeholder="Enter your password" />
                <button type="button" aria-label={showPassword ? 'Hide password' : 'Show password'} onClick={() => setShowPassword((v) => !v)}>
                  {showPassword ? <EyeOff /> : <Eye />}
                </button>
              </div>
              {errors.password && <span className="field-error">{errors.password.message}</span>}
            </label>
            <div className="auth-options">
              <label className="checkbox-label"><input type="checkbox" checked={rememberMe} onChange={(e) => setRememberMe(e.target.checked)} /><span>Remember me</span></label>
              <Link to="/forgot-password">Forgot password?</Link>
            </div>
            <button type="submit" disabled={isSubmitting} className="primary-button">
              {isSubmitting ? 'Signing in...' : 'Sign in'}
            </button>
          </form>
          <p className="auth-switch">Don&apos;t have an account? <Link to="/register">Create account</Link></p>
        </div>
      </section>
    </main>
  )
}
