import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react'
import { fetchCurrentUser, login as loginApi, signup as signupApi } from '../api/auth'
import { setAuthToken, setUnauthorizedHandler } from '../api/client'
import { decodeJwtExpiry } from '../utils/format'

const AuthContext = createContext(null)

function normalizeUser(raw) {
  if (!raw) return null
  return {
    id: raw.id,
    name: raw.name || raw.displayName || 'Fan',
    email: raw.email || '',
    role: raw.role || 'FAN',
  }
}

export function AuthProvider({ children }) {
  // JWT stays strictly in memory (never localStorage/sessionStorage), matching backend docs.
  const [token, setToken] = useState(null)
  const [user, setUser] = useState(null)
  const [sessionExpired, setSessionExpired] = useState(false)
  const [authModal, setAuthModal] = useState({ open: false, mode: 'login', reason: '' })
  const expiryTimerRef = useRef(null)

  const clearSession = useCallback(({ expired = false } = {}) => {
    if (expiryTimerRef.current) {
      clearTimeout(expiryTimerRef.current)
      expiryTimerRef.current = null
    }
    setAuthToken(null)
    setToken(null)
    setUser(null)
    if (expired) {
      setSessionExpired(true)
    }
  }, [])

  const applySession = useCallback(
    (response) => {
      const nextToken = response?.token || response?.accessToken
      if (!nextToken) throw new Error('Server did not return an access token.')
      const nextUser = normalizeUser(response?.user || response)

      if (expiryTimerRef.current) {
        clearTimeout(expiryTimerRef.current)
        expiryTimerRef.current = null
      }

      setAuthToken(nextToken)
      setToken(nextToken)
      setUser(nextUser)
      setSessionExpired(false)

      const expiresAtMs = decodeJwtExpiry(nextToken)
      if (expiresAtMs) {
        const remainingMs = Math.max(0, expiresAtMs - Date.now())
        expiryTimerRef.current = setTimeout(() => {
          clearSession({ expired: true })
        }, remainingMs)
      }
      return nextUser
    },
    [clearSession]
  )

  useEffect(() => {
    setUnauthorizedHandler(() => {
      clearSession({ expired: true })
    })
    return () => {
      setUnauthorizedHandler(null)
      if (expiryTimerRef.current) clearTimeout(expiryTimerRef.current)
    }
  }, [clearSession])

  const login = useCallback(
    async ({ email, password }) => {
      const data = await loginApi({ email, password })
      const nextUser = applySession(data)
      setAuthModal({ open: false, mode: 'login', reason: '' })
      return nextUser
    },
    [applySession]
  )

  const signup = useCallback(
    async ({ displayName, email, password }) => {
      const data = await signupApi({ displayName, email, password })
      const nextUser = applySession(data)
      setAuthModal({ open: false, mode: 'login', reason: '' })
      return nextUser
    },
    [applySession]
  )

  const refreshProfile = useCallback(async () => {
    if (!token) return null
    try {
      const profile = await fetchCurrentUser()
      const nextUser = normalizeUser(profile)
      setUser(nextUser)
      return nextUser
    } catch {
      return null
    }
  }, [token])

  const logout = useCallback(() => {
    clearSession({ expired: false })
  }, [clearSession])

  const dismissExpiredBanner = useCallback(() => {
    setSessionExpired(false)
  }, [])

  const openAuthModal = useCallback((mode = 'login', reason = '') => {
    setAuthModal({ open: true, mode, reason })
  }, [])

  const closeAuthModal = useCallback(() => {
    setAuthModal((prev) => ({ ...prev, open: false }))
  }, [])

  const value = useMemo(
    () => ({
      token,
      user,
      isAuthenticated: Boolean(token && user),
      isFan: user?.role === 'FAN',
      isAdmin: user?.role === 'ADMIN',
      sessionExpired,
      authModal,
      login,
      signup,
      logout,
      refreshProfile,
      dismissExpiredBanner,
      openAuthModal,
      closeAuthModal,
    }),
    [
      token,
      user,
      sessionExpired,
      authModal,
      login,
      signup,
      logout,
      refreshProfile,
      dismissExpiredBanner,
      openAuthModal,
      closeAuthModal,
    ]
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used inside an AuthProvider')
  return ctx
}
