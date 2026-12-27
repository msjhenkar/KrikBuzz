import { useEffect, useRef, useState } from 'react'
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom'
import {
  Activity,
  AlertCircle,
  Home,
  LogIn,
  LogOut,
  Shield,
  Target,
  Trophy,
  User,
  X,
} from 'lucide-react'
import { useAuth } from '../../context/AuthContext'
import { cn } from '../../utils/format'
import { Button } from '../ui/Button'
import { AuthModal } from './AuthModal'

const NAV_ITEMS = [
  { to: '/', label: 'Home', icon: Home, end: true },
  { to: '/matches', label: 'Matches', icon: Activity, end: false },
  { to: '/matches/demo?tab=predictions', label: 'Predictions', icon: Target, matchTab: 'predictions' },
  { to: '/matches/demo?tab=leaderboard', label: 'Leaderboard', icon: Trophy, matchTab: 'leaderboard' },
]

function KrikBuzzMark() {
  return (
    <svg
      width="24"
      height="24"
      viewBox="0 0 24 24"
      fill="none"
      aria-hidden="true"
      className="shrink-0"
    >
      <rect width="24" height="24" rx="5" fill="#00C896" />
      <path d="M8 6.5V17.5M12 5.5V17.5M16 6.5V17.5" stroke="#062018" strokeWidth="2.1" strokeLinecap="round" />
      <path d="M6.8 6.5H17.2" stroke="#062018" strokeWidth="1.8" strokeLinecap="round" />
      <circle cx="17.5" cy="16.5" r="2.2" fill="#FF4545" />
    </svg>
  )
}

export function AppShell({ children }) {
  const { user, isAuthenticated, isAdmin, logout, sessionExpired, dismissExpiredBanner, openAuthModal } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  const [menuOpen, setMenuOpen] = useState(false)
  const menuRef = useRef(null)

  const searchParams = new URLSearchParams(location.search)
  const currentTab = searchParams.get('tab')

  useEffect(() => {
    setMenuOpen(false)
  }, [location.pathname, location.search])

  useEffect(() => {
    if (!menuOpen) return undefined
    const handleClick = (e) => {
      if (menuRef.current && !menuRef.current.contains(e.target)) {
        setMenuOpen(false)
      }
    }
    document.addEventListener('mousedown', handleClick)
    return () => document.removeEventListener('mousedown', handleClick)
  }, [menuOpen])

  const isNavActive = (item) => {
    if (item.matchTab) {
      return location.pathname.startsWith('/matches/') && currentTab === item.matchTab
    }
    if (item.to === '/') return location.pathname === '/'
    if (item.to === '/matches') {
      return (
        location.pathname === '/matches' ||
        (location.pathname.startsWith('/matches/') && !['predictions', 'leaderboard'].includes(currentTab))
      )
    }
    return false
  }

  return (
    <div className="min-h-screen flex flex-col bg-[#080F19] text-[#F8FAFC]">
      {/* Desktop & Mobile Header */}
      <header className="sticky top-0 z-40 h-14 border-b border-[#1E2D42] bg-[#0B1422]">
        <div className="max-w-7xl mx-auto h-full px-4 sm:px-6 flex items-center justify-between gap-4">
          <div className="flex items-center gap-6 min-w-0">
            <Link
              to="/"
              className="flex items-center gap-2.5 shrink-0 focus-visible:outline-2 focus-visible:outline-[#00C896] rounded"
            >
              <KrikBuzzMark />
              <div className="leading-none">
                <span className="block text-[15px] font-bold tracking-tight text-[#F8FAFC]">
                  Krik<span className="text-[#00C896]">Buzz</span>
                </span>
                <span className="hidden sm:block text-[10px] font-medium text-[#94A3B8] tracking-wide mt-0.5">
                  Every Ball. Every Moment.
                </span>
              </div>
            </Link>

            <nav className="hidden md:flex items-center h-14 gap-1" aria-label="Primary navigation">
              {NAV_ITEMS.map((item) => {
                const active = isNavActive(item)
                const Icon = item.icon
                return (
                  <Link
                    key={item.to}
                    to={item.to}
                    className={cn(
                      'relative h-full px-3 inline-flex items-center gap-1.5 text-sm font-medium transition-colors',
                      active ? 'text-[#F8FAFC]' : 'text-[#94A3B8] hover:text-[#F8FAFC]'
                    )}
                    aria-current={active ? 'page' : undefined}
                  >
                    <Icon className={cn('h-4 w-4', active ? 'text-[#00C896]' : 'text-[#64748B]')} aria-hidden="true" />
                    <span>{item.label}</span>
                    {active && (
                      <span
                        className="absolute bottom-0 left-2 right-2 h-0.5 bg-[#00C896]"
                        aria-hidden="true"
                      />
                    )}
                  </Link>
                )
              })}
            </nav>
          </div>

          <div className="flex items-center gap-2 shrink-0">
            {isAdmin && (
              <Link
                to="/admin"
                className={cn(
                  'inline-flex items-center gap-1.5 h-8 px-2.5 rounded border text-[11px] font-semibold uppercase tracking-wider transition-colors',
                  location.pathname.startsWith('/admin')
                    ? 'border-[#3B82F6] bg-[#3B82F6]/20 text-[#93C5FD]'
                    : 'border-[#3B82F6]/40 bg-[#3B82F6]/10 text-[#60A5FA] hover:bg-[#3B82F6]/18'
                )}
              >
                <Shield className="h-3.5 w-3.5" aria-hidden="true" />
                <span>Admin</span>
              </Link>
            )}

            <NavLink
              to="/matches/demo"
              className="hidden sm:inline-flex items-center gap-1.5 h-8 px-2.5 rounded border border-[#FF4545]/40 bg-[#FF4545]/10 text-[#FF6B6B] text-[11px] font-semibold uppercase tracking-wider hover:bg-[#FF4545]/18 transition-colors"
            >
              <span className="h-1.5 w-1.5 rounded-full bg-[#FF4545] animate-live-pulse" aria-hidden="true" />
              <span>Demo Live</span>
            </NavLink>

            {isAuthenticated ? (
              <div className="relative" ref={menuRef}>
                <button
                  type="button"
                  onClick={() => setMenuOpen((v) => !v)}
                  className="inline-flex items-center gap-2 h-8 px-2.5 rounded-md border border-[#2B3E59] bg-[#111C2C] hover:bg-[#162336] text-sm transition-colors"
                  aria-expanded={menuOpen}
                  aria-haspopup="menu"
                >
                  <User className="h-3.5 w-3.5 text-[#00C896]" aria-hidden="true" />
                  <span className="max-w-[110px] truncate text-xs font-medium text-[#F8FAFC]">
                    {user.name}
                  </span>
                  <span
                    className={cn(
                      'hidden sm:inline-block rounded px-1.5 py-0.5 text-[10px] font-semibold uppercase',
                      isAdmin
                        ? 'bg-[#3B82F6]/15 text-[#60A5FA]'
                        : 'bg-[#00C896]/15 text-[#00C896]'
                    )}
                  >
                    {user.role}
                  </span>
                </button>

                {menuOpen && (
                  <div
                    role="menu"
                    className="absolute right-0 mt-1.5 w-56 rounded-md border border-[#2B3E59] bg-[#111C2C] py-1 z-50"
                  >
                    <div className="px-3 py-2 border-b border-[#1E2D42]">
                      <p className="text-xs font-semibold text-[#F8FAFC] truncate">{user.name}</p>
                      <p className="text-[11px] text-[#94A3B8] truncate">{user.email}</p>
                      <div className="mt-1.5 inline-flex items-center gap-1 text-[10px] font-semibold uppercase tracking-wide text-[#00C896]">
                        <Shield className="h-3 w-3" aria-hidden="true" />
                        <span>{user.role} account · tab session</span>
                      </div>
                    </div>
                    {isAdmin && (
                      <Link
                        to="/admin"
                        role="menuitem"
                        onClick={() => setMenuOpen(false)}
                        className="w-full px-3 py-2 text-left text-xs font-medium text-[#60A5FA] hover:bg-[#162336] flex items-center gap-2 transition-colors"
                      >
                        <Shield className="h-3.5 w-3.5" aria-hidden="true" />
                        <span>Open Admin Console</span>
                      </Link>
                    )}
                    <button
                      type="button"
                      role="menuitem"
                      onClick={() => {
                        logout()
                        setMenuOpen(false)
                      }}
                      className="w-full px-3 py-2 text-left text-xs font-medium text-[#FF6B6B] hover:bg-[#162336] flex items-center gap-2 transition-colors"
                    >
                      <LogOut className="h-3.5 w-3.5" aria-hidden="true" />
                      <span>Sign out</span>
                    </button>
                  </div>
                )}
              </div>
            ) : (
              <div className="flex items-center gap-1.5">
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => navigate('/login')}
                >
                  <LogIn className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>Log in</span>
                </Button>
                <Button
                  variant="primary"
                  size="sm"
                  onClick={() => navigate('/signup')}
                >
                  Sign up
                </Button>
              </div>
            )}
          </div>
        </div>
      </header>

      {/* Expired Session Banner */}
      {sessionExpired && (
        <div
          className="border-b border-amber-500/35 bg-amber-500/10"
          role="alert"
        >
          <div className="max-w-7xl mx-auto px-4 sm:px-6 py-2 flex items-center justify-between gap-3 flex-wrap">
            <div className="flex items-center gap-2 text-xs text-amber-200">
              <AlertCircle className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span>Your session expired (JWT tokens last 15 minutes). Sign in again to predict or chat.</span>
            </div>
            <div className="flex items-center gap-2">
              <Button
                variant="primary"
                size="sm"
                onClick={() => openAuthModal('login', 'Your previous session expired.')}
              >
                Sign in again
              </Button>
              <button
                type="button"
                onClick={dismissExpiredBanner}
                className="p-1 text-amber-200/80 hover:text-amber-100"
                aria-label="Dismiss session expired notice"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Main Content */}
      <main className="flex-1 pb-20 md:pb-10">{children}</main>

      {/* Compact Footer */}
      <footer className="hidden md:block border-t border-[#1E2D42] bg-[#0B1422]">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 py-4 flex items-center justify-between gap-4 text-xs text-[#64748B]">
          <div className="flex items-center gap-2">
            <span className="font-semibold text-[#94A3B8]">KrikBuzz</span>
            <span>·</span>
            <span>Every Ball. Every Moment.</span>
          </div>
          <div className="flex items-center gap-4">
            <Link to="/matches/demo" className="hover:text-[#F8FAFC] transition-colors">
              Live Match Centre
            </Link>
            <Link to="/matches/demo?tab=predictions" className="hover:text-[#F8FAFC] transition-colors">
              Predictions
            </Link>
            <Link to="/matches/demo?tab=leaderboard" className="hover:text-[#F8FAFC] transition-colors">
              Leaderboard
            </Link>
          </div>
        </div>
      </footer>

      {/* Mobile Bottom Navigation */}
      <nav
        className="md:hidden fixed bottom-0 left-0 right-0 z-40 h-16 border-t border-[#1E2D42] bg-[#0B1422] grid grid-cols-4"
        aria-label="Mobile navigation"
      >
        {NAV_ITEMS.map((item) => {
          const active = isNavActive(item)
          const Icon = item.icon
          return (
            <Link
              key={item.to}
              to={item.to}
              className={cn(
                'flex flex-col items-center justify-center gap-1 text-[11px] font-medium transition-colors',
                active ? 'text-[#00C896]' : 'text-[#94A3B8] hover:text-[#F8FAFC]'
              )}
              aria-current={active ? 'page' : undefined}
            >
              <Icon className="h-4 w-4" aria-hidden="true" />
              <span>{item.label}</span>
            </Link>
          )
        })}
      </nav>

      {/* Contextual Auth Modal */}
      <AuthModal />
    </div>
  )
}
