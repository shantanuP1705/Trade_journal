import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link, useNavigate } from 'react-router-dom'
import { z } from 'zod'
import { zodResolver } from '@hookform/resolvers/zod'
import axios from 'axios'
import { BarChart3, Eye, EyeOff, LockKeyhole, Sparkles, TrendingUp } from 'lucide-react'
import { firebaseAuth } from '@/features/auth/firebase'
import { useAuth } from '@/features/auth/AuthContext'

const registerSchema = z.object({
  name: z.string().min(2, 'Name must be at least 2 characters').max(120),
  email: z.string().email('Enter a valid email address'),
  password: z.string().min(8, 'Password must be at least 8 characters').max(128),
  confirmPassword: z.string(),
  terms: z.boolean().refine((value) => value, 'Accept the terms to continue'),
}).refine((values) => values.password === values.confirmPassword, {
  message: 'Passwords do not match',
  path: ['confirmPassword'],
})

type RegisterFormValues = z.infer<typeof registerSchema>

export function RegisterPage() {
  const { register: registerUser, loginWithGoogle } = useAuth()
  const navigate = useNavigate()
  const [serverError, setServerError] = useState<string | null>(null)
  const [isGoogleSigningIn, setIsGoogleSigningIn] = useState(false)
  const [showPassword, setShowPassword] = useState(false)

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<RegisterFormValues>({
    resolver: zodResolver(registerSchema),
  })

  const onSubmit = async (values: RegisterFormValues) => {
    setServerError(null)
    try {
      await registerUser({ name: values.name, email: values.email, password: values.password })
      navigate('/dashboard', { replace: true })
    } catch (err) {
      if (axios.isAxiosError(err)) {
        setServerError(err.response?.data?.error?.message ?? 'Could not create account')
      } else {
        setServerError('Unable to register right now')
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
      setServerError(err instanceof Error ? err.message : 'Unable to sign in with Google')
    } finally {
      setIsGoogleSigningIn(false)
    }
  }

  return (
    <main className="auth-shell">
      <section className="auth-showcase">
        <div className="auth-brand"><span className="brand-mark"><TrendingUp /></span><span>TradeIQ</span></div>
        <div className="showcase-copy">
          <span className="eyebrow"><Sparkles /> AI-POWERED TRADING JOURNAL</span>
          <h1>Build discipline.<br />Improve every trade.</h1>
          <p>Connect your accounts, review performance, and turn mistakes into better decisions.</p>
        </div>
        <div className="feature-list">
          <span><BarChart3 /> Performance analytics</span><span><LockKeyhole /> Smart journaling</span><span><Sparkles /> AI trading insights</span>
        </div>
      </section>
      <section className="auth-panel">
        <div className="auth-card">
          <h2>Create account</h2>
          <p className="auth-subtitle">Start your trading journal today</p>
          <button type="button" onClick={onGoogleSignIn} disabled={isGoogleSigningIn || !firebaseAuth} className="google-button">
            <span className="google-g">G</span>{isGoogleSigningIn ? 'Connecting to Google...' : 'Continue with Google'}
          </button>
          <div className="auth-divider"><span>OR</span></div>
          {serverError && <div className="auth-error">{serverError}</div>}
          <form onSubmit={handleSubmit(onSubmit)} className="auth-form">
            <label>Full name<input type="text" {...register('name')} placeholder="Your name" />{errors.name && <span className="field-error">{errors.name.message}</span>}</label>
            <label>Email address<input type="email" {...register('email')} placeholder="trader@example.com" />{errors.email && <span className="field-error">{errors.email.message}</span>}</label>
            <label>Password<div className="password-field"><input type={showPassword ? 'text' : 'password'} {...register('password')} placeholder="At least 8 characters" /><button type="button" onClick={() => setShowPassword((v) => !v)}>{showPassword ? <EyeOff /> : <Eye />}</button></div>{errors.password && <span className="field-error">{errors.password.message}</span>}</label>
            <label>Confirm password<input type={showPassword ? 'text' : 'password'} {...register('confirmPassword')} placeholder="Repeat password" />{errors.confirmPassword && <span className="field-error">{errors.confirmPassword.message}</span>}</label>
            <label className="checkbox-label terms-label"><input type="checkbox" {...register('terms')} /><span>I agree to the Terms &amp; Privacy Policy</span></label>
            {errors.terms && <span className="field-error">{errors.terms.message}</span>}
            <button type="submit" disabled={isSubmitting} className="primary-button">{isSubmitting ? 'Creating account...' : 'Create account'}</button>
          </form>
          <p className="auth-switch">Already have an account? <Link to="/login">Sign in</Link></p>
        </div>
      </section>
    </main>
  )
}
