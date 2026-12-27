import { useState } from 'react'
import { Link } from 'react-router-dom'
import { sendPasswordResetEmail } from '@firebase/auth'
import { TrendingUp } from 'lucide-react'
import { firebaseAuth } from '@/features/auth/firebase'

export function ForgotPasswordPage() {
  const [email, setEmail] = useState('')
  const [message, setMessage] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [sending, setSending] = useState(false)

  const submit = async (event: React.FormEvent) => {
    event.preventDefault()
    setError(null)
    setMessage(null)
    if (!firebaseAuth) {
      setError('Password reset is unavailable until Firebase is configured.')
      return
    }
    setSending(true)
    try {
      await sendPasswordResetEmail(firebaseAuth, email)
      setMessage('If this email is registered, a reset link has been sent.')
    } catch {
      setError('Unable to send the reset link. Check the email address and try again.')
    } finally {
      setSending(false)
    }
  }

  return (
    <main className="auth-shell auth-shell-simple">
      <section className="auth-panel">
        <div className="auth-card">
          <div className="auth-brand auth-brand-dark"><span className="brand-mark"><TrendingUp /></span><span>TradeIQ</span></div>
          <h2>Reset password</h2>
          <p className="auth-subtitle">Enter your email to receive a password reset link.</p>
          {message && <div className="auth-success">{message}</div>}
          {error && <div className="auth-error">{error}</div>}
          <form onSubmit={submit} className="auth-form">
            <label>Email address<input type="email" required value={email} onChange={(e) => setEmail(e.target.value)} placeholder="trader@example.com" /></label>
            <button type="submit" disabled={sending} className="primary-button">{sending ? 'Sending...' : 'Send reset link'}</button>
          </form>
          <p className="auth-switch"><Link to="/login">Return to sign in</Link></p>
        </div>
      </section>
    </main>
  )
}
