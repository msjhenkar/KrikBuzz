import { loginDestination } from '../utils/loginDestination'
import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { AlertCircle, Lock } from 'lucide-react'
import { useAuth } from '../context/AuthContext'
import { Button } from '../components/ui/Button'

export function AuthPage({ mode = 'login' }) {
  const isSignup = mode === 'signup'
  const navigate = useNavigate()
  const { login, signup } = useAuth()

  const [displayName, setDisplayName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const [fieldErrors, setFieldErrors] = useState({})

  const validate = () => {
    const next = {}
    if (isSignup && !displayName.trim()) next.displayName = 'Display name is required.'
    if (!email.trim()) next.email = 'Email is required.'
    else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) next.email = 'Enter a valid email address.'
    if (!password) next.password = 'Password is required.'
    else if (new TextEncoder().encode(password).length > 72) next.password = 'Password must be 72 bytes or fewer.'
    setFieldErrors(next)
    return Object.keys(next).length === 0
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    setError('')
    if (!validate()) return
    setSubmitting(true)
    try {
      let signedInUser
      if (isSignup) {
        signedInUser = await signup({ displayName: displayName.trim(), email: email.trim(), password })
      } else {
        signedInUser = await login({ email: email.trim(), password })
      }
      navigate(loginDestination(signedInUser), { replace: true })
    } catch (err) {
      if (err?.validationErrors && Object.keys(err.validationErrors).length) {
        setFieldErrors(err.validationErrors)
      }
      setError(err?.message || 'Unable to authenticate. Check your details and try again.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="max-w-md mx-auto px-4 py-12">
      <div className="border border-[#1E2D42] bg-[#111C2C] rounded-md p-6">
        <h1 className="text-xl font-bold text-[#F8FAFC] tracking-tight">
          {isSignup ? 'Create a KrikBuzz account' : 'Log in to KrikBuzz'}
        </h1>
        <p className="text-xs text-[#94A3B8] mt-1.5 leading-relaxed">
          {isSignup
            ? 'Join KrikBuzz to predict over run ranges, climb the live leaderboard, and chat during matches.'
            : 'Sign in with your KrikBuzz account to continue.'}
        </p>

        {error && (
          <div className="mt-4 flex items-start gap-2 rounded border border-[#FF4545]/40 bg-[#FF4545]/10 px-3 py-2 text-xs text-[#FF8A8A]">
            <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" aria-hidden="true" />
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} className="mt-5 space-y-4" noValidate>
          {isSignup && (
            <div>
              <label htmlFor="auth-name" className="block text-xs font-medium text-[#94A3B8] mb-1">
                Display name
              </label>
              <input
                id="auth-name"
                type="text"
                autoComplete="name"
                value={displayName}
                onChange={(e) => setDisplayName(e.target.value)}
                placeholder="e.g. Mira Sharma"
                className="w-full h-10 rounded-md border border-[#2B3E59] bg-[#080F19] px-3 text-sm text-[#F8FAFC] placeholder:text-[#64748B] focus:border-[#00C896] focus:outline-none"
              />
              {fieldErrors.displayName && (
                <p className="text-[11px] text-[#FF6B6B] mt-1">{fieldErrors.displayName}</p>
              )}
            </div>
          )}

          <div>
            <label htmlFor="auth-email" className="block text-xs font-medium text-[#94A3B8] mb-1">
              Email address
            </label>
            <input
              id="auth-email"
              type="email"
              autoComplete="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="you@example.com"
              className="w-full h-10 rounded-md border border-[#2B3E59] bg-[#080F19] px-3 text-sm text-[#F8FAFC] placeholder:text-[#64748B] focus:border-[#00C896] focus:outline-none"
            />
            {fieldErrors.email && (
              <p className="text-[11px] text-[#FF6B6B] mt-1">{fieldErrors.email}</p>
            )}
          </div>

          <div>
            <label htmlFor="auth-password" className="block text-xs font-medium text-[#94A3B8] mb-1">
              Password
            </label>
            <input
              id="auth-password"
              type="password"
              autoComplete={isSignup ? 'new-password' : 'current-password'}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Enter password"
              className="w-full h-10 rounded-md border border-[#2B3E59] bg-[#080F19] px-3 text-sm text-[#F8FAFC] placeholder:text-[#64748B] focus:border-[#00C896] focus:outline-none"
            />
            {fieldErrors.password && (
              <p className="text-[11px] text-[#FF6B6B] mt-1">{fieldErrors.password}</p>
            )}
          </div>

          <Button type="submit" variant="primary" size="lg" className="w-full" disabled={submitting}>
            {submitting ? (isSignup ? 'Creating accountâ€¦' : 'Signing inâ€¦') : isSignup ? 'Create account' : 'Log in'}
          </Button>
        </form>

        <div className="mt-5 pt-4 border-t border-[#1E2D42] flex items-center justify-between text-xs">
          <span className="inline-flex items-center gap-1 text-[#64748B]">
            <Lock className="h-3 w-3" aria-hidden="true" />
            <span>Tab session (15m)</span>
          </span>
          {isSignup ? (
            <Link to="/login" className="text-[#00C896] hover:underline font-medium">
              Already have an account?
            </Link>
          ) : (
            <Link to="/signup" className="text-[#00C896] hover:underline font-medium">
              Create an account
            </Link>
          )}
        </div>
      </div>
    </div>
  )
}
