import { loginDestination } from '../../utils/loginDestination'
import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { AlertCircle, Lock, X } from 'lucide-react'
import { useAuth } from '../../context/AuthContext'
import { Button } from '../ui/Button'

export function AuthModal() {
  const { authModal, closeAuthModal, login, signup } = useAuth()
  const navigate = useNavigate()
  const [mode, setMode] = useState(authModal.mode || 'login')
  const [displayName, setDisplayName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const [fieldErrors, setFieldErrors] = useState({})

  useEffect(() => {
    if (authModal.open) {
      setMode(authModal.mode || 'login')
      setError('')
      setFieldErrors({})
      setPassword('')
    }
  }, [authModal.open, authModal.mode])

  useEffect(() => {
    if (!authModal.open) return undefined
    const onKey = (e) => {
      if (e.key === 'Escape') closeAuthModal()
    }
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  }, [authModal.open, closeAuthModal])

  if (!authModal.open) return null

  const isSignup = mode === 'signup'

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
      setDisplayName('')
      setEmail('')
      setPassword('')
      navigate(loginDestination(signedInUser), { replace: true })
    } catch (err) {
      if (err?.validationErrors && Object.keys(err.validationErrors).length) {
        setFieldErrors(err.validationErrors)
      }
      setError(err?.message || 'Unable to authenticate. Check your credentials and try again.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="kb-auth-modal-title"
      onClick={(e) => {
        if (e.target === e.currentTarget) closeAuthModal()
      }}
    >
      <div className="w-full max-w-md rounded-md border border-[#2B3E59] bg-[#111C2C] p-6">
        <div className="flex items-start justify-between gap-3 mb-4">
          <div>
            <h2 id="kb-auth-modal-title" className="text-lg font-bold text-[#F8FAFC]">
              {isSignup ? 'Create a KrikBuzz account' : 'Sign in to KrikBuzz'}
            </h2>
            <p className="text-xs text-[#94A3B8] mt-1">
              {authModal.reason ||
                (isSignup
                  ? 'New accounts receive the FAN role for predictions and live chat.'
                  : 'Refreshing this tab keeps you signed in until your session expires.')}
            </p>
          </div>
          <button
            type="button"
            onClick={closeAuthModal}
            className="p-1 text-[#94A3B8] hover:text-[#F8FAFC] rounded"
            aria-label="Close sign in dialog"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        {error && (
          <div className="mb-4 flex items-start gap-2 rounded border border-[#FF4545]/40 bg-[#FF4545]/10 px-3 py-2 text-xs text-[#FF8A8A]">
            <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" aria-hidden="true" />
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-3.5" noValidate>
          {isSignup && (
            <div>
              <label htmlFor="modal-name" className="block text-xs font-medium text-[#94A3B8] mb-1">
                Display name
              </label>
              <input
                id="modal-name"
                type="text"
                autoComplete="name"
                value={displayName}
                onChange={(e) => setDisplayName(e.target.value)}
                placeholder="e.g. Mira Sharma"
                className="w-full h-9 rounded-md border border-[#2B3E59] bg-[#080F19] px-3 text-sm text-[#F8FAFC] placeholder:text-[#64748B] focus:border-[#00C896] focus:outline-none"
              />
              {fieldErrors.displayName && (
                <p className="text-[11px] text-[#FF6B6B] mt-1">{fieldErrors.displayName}</p>
              )}
            </div>
          )}

          <div>
            <label htmlFor="modal-email" className="block text-xs font-medium text-[#94A3B8] mb-1">
              Email address
            </label>
            <input
              id="modal-email"
              type="email"
              autoComplete="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="you@example.com"
              className="w-full h-9 rounded-md border border-[#2B3E59] bg-[#080F19] px-3 text-sm text-[#F8FAFC] placeholder:text-[#64748B] focus:border-[#00C896] focus:outline-none"
            />
            {fieldErrors.email && (
              <p className="text-[11px] text-[#FF6B6B] mt-1">{fieldErrors.email}</p>
            )}
          </div>

          <div>
            <label htmlFor="modal-password" className="block text-xs font-medium text-[#94A3B8] mb-1">
              Password
            </label>
            <input
              id="modal-password"
              type="password"
              autoComplete={isSignup ? 'new-password' : 'current-password'}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Enter password"
              className="w-full h-9 rounded-md border border-[#2B3E59] bg-[#080F19] px-3 text-sm text-[#F8FAFC] placeholder:text-[#64748B] focus:border-[#00C896] focus:outline-none"
            />
            {fieldErrors.password && (
              <p className="text-[11px] text-[#FF6B6B] mt-1">{fieldErrors.password}</p>
            )}
          </div>

          <Button
            type="submit"
            variant="primary"
            size="lg"
            className="w-full mt-1"
            disabled={submitting}
          >
            {submitting ? (isSignup ? 'Creating accountâ€¦' : 'Signing inâ€¦') : isSignup ? 'Create account' : 'Sign in'}
          </Button>
        </form>

        <div className="mt-4 pt-4 border-t border-[#1E2D42] flex items-center justify-between text-xs">
          <span className="inline-flex items-center gap-1 text-[#64748B]">
            <Lock className="h-3 w-3" aria-hidden="true" />
            <span>Tab session</span>
          </span>
          <button
            type="button"
            onClick={() => {
              setMode(isSignup ? 'login' : 'signup')
              setError('')
              setFieldErrors({})
            }}
            className="text-[#00C896] hover:underline font-medium"
          >
            {isSignup ? 'Already registered? Sign in' : 'New here? Create an account'}
          </button>
        </div>
      </div>
    </div>
  )
}
