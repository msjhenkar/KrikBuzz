import { useEffect, useState } from 'react'
import { Link, Navigate, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import {
  Activity,
  AlertCircle,
  ExternalLink,
  LayoutDashboard,
  LogOut,
  Menu,
  MessageSquare,
  Play,
  Shield,
  UserCog,
  X,
} from 'lucide-react'
import { useAuth } from '../../context/AuthContext'
import { cn } from '../../utils/format'
import { Badge } from '../ui/Badge'

const ADMIN_NAV = [
  { to: '/admin', label: 'Overview', icon: LayoutDashboard, end: true },
  { to: '/admin/scoring', label: 'Manual Scoring', icon: Activity },
  { to: '/admin/simulation', label: 'Simulation', icon: Play },
  { to: '/admin/monitor', label: 'Live Monitor', icon: MessageSquare },
  { to: '/admin/account', label: 'Account & APIs', icon: UserCog },
]

function pageTitleForPath(pathname) {
  if (pathname.startsWith('/admin/scoring')) return 'Manual Scoring Console'
  if (pathname.startsWith('/admin/simulation')) return 'Match Simulation Controls'
  if (pathname.startsWith('/admin/monitor')) return 'Live Chat & Standings Monitor'
  if (pathname.startsWith('/admin/account')) return 'Account & Backend Capabilities'
  return 'Operations Overview'
}

export function AdminLayout() {
  const { user, isAuthenticated, isAdmin, logout, sessionExpired, dismissExpiredBanner } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  const [drawerOpen, setDrawerOpen] = useState(false)

  useEffect(() => {
    setDrawerOpen(false)
  }, [location.pathname])

  if (!isAuthenticated) {
    return <Navigate to="/login" replace />
  }

  if (!isAdmin) return <Navigate to="/" replace />

  const sidebarContent = (
    <div className="flex flex-col h-full bg-[#0B1422]">
      {/* Brand Header */}
      <div className="h-14 px-4 border-b border-[#1E2D42] flex items-center justify-between gap-2 shrink-0">
        <Link to="/admin" className="flex items-center gap-2.5 min-w-0">
          <div className="h-8 w-8 rounded-md bg-[#3B82F6]/15 border border-[#3B82F6]/40 flex items-center justify-center shrink-0">
            <Shield className="h-4 w-4 text-[#60A5FA]" aria-hidden="true" />
          </div>
          <div className="leading-none min-w-0">
            <span className="block text-sm font-bold tracking-tight text-[#F8FAFC] truncate">
              Krik<span className="text-[#00C896]">Buzz</span>
            </span>
            <span className="block text-[10px] font-semibold uppercase tracking-wider text-[#60A5FA] mt-0.5">
              Admin Console
            </span>
          </div>
        </Link>
        <button
          type="button"
          onClick={() => setDrawerOpen(false)}
          className="lg:hidden p-1 text-[#94A3B8] hover:text-[#F8FAFC]"
          aria-label="Close navigation drawer"
        >
          <X className="h-4 w-4" />
        </button>
      </div>

      {/* Nav Links */}
      <nav aria-label="Admin dashboard navigation" className="flex-1 p-3 space-y-1 overflow-y-auto">
        <p className="px-3 pb-1.5 text-[10px] font-semibold uppercase tracking-wider text-[#64748B]">
          Operations
        </p>
        {ADMIN_NAV.map((item) => {
          const Icon = item.icon
          return (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.end}
              className={({ isActive }) =>
                cn(
                  'flex items-center gap-2.5 h-9 px-3 rounded text-sm font-medium transition-colors',
                  isActive
                    ? 'bg-[#00C896]/14 text-[#00C896] border border-[#00C896]/35'
                    : 'text-[#94A3B8] hover:text-[#F8FAFC] hover:bg-[#162336] border border-transparent'
                )
              }
            >
              <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span>{item.label}</span>
            </NavLink>
          )
        })}
      </nav>

      {/* Operator Footer */}
      <div className="p-3 border-t border-[#1E2D42] space-y-2.5 shrink-0">
        <div className="px-2.5 py-2 rounded border border-[#1E2D42] bg-[#111C2C]">
          <div className="flex items-center justify-between gap-2">
            <p className="text-xs font-semibold text-[#F8FAFC] truncate">{user.name}</p>
            <Badge tone="secondary">ADMIN</Badge>
          </div>
          <p className="text-[11px] text-[#94A3B8] truncate mt-0.5">{user.email}</p>
        </div>

        <Link
          to="/"
          className="w-full h-8 px-2.5 rounded border border-[#1E2D42] hover:bg-[#162336] text-xs font-medium text-[#94A3B8] hover:text-[#F8FAFC] flex items-center justify-between transition-colors"
        >
          <span>View Fan Site</span>
          <ExternalLink className="h-3.5 w-3.5" aria-hidden="true" />
        </Link>

        <button
          type="button"
          onClick={() => {
            logout()
            navigate('/login', { replace: true })
          }}
          className="w-full h-8 px-2.5 rounded border border-[#FF4545]/30 bg-[#FF4545]/8 hover:bg-[#FF4545]/16 text-xs font-medium text-[#FF6B6B] flex items-center justify-center gap-1.5 transition-colors"
        >
          <LogOut className="h-3.5 w-3.5" aria-hidden="true" />
          <span>Sign out</span>
        </button>
      </div>
    </div>
  )

  return (
    <div className="min-h-screen bg-[#080F19] text-[#F8FAFC] flex">
      {/* Desktop Fixed Sidebar */}
      <aside className="hidden lg:block w-64 shrink-0 border-r border-[#1E2D42] sticky top-0 h-screen">
        {sidebarContent}
      </aside>

      {/* Mobile Drawer Overlay */}
      {drawerOpen && (
        <div
          className="fixed inset-0 z-50 lg:hidden flex bg-black/65"
          onClick={(e) => {
            if (e.target === e.currentTarget) setDrawerOpen(false)
          }}
        >
          <aside className="w-64 h-full border-r border-[#1E2D42]">{sidebarContent}</aside>
        </div>
      )}

      {/* Main Column */}
      <div className="flex-1 min-w-0 flex flex-col">
        {/* Console Top Bar */}
        <header className="sticky top-0 z-30 h-14 border-b border-[#1E2D42] bg-[#0B1422] px-4 sm:px-6 flex items-center justify-between gap-3">
          <div className="flex items-center gap-3 min-w-0">
            <button
              type="button"
              onClick={() => setDrawerOpen(true)}
              className="lg:hidden p-1.5 rounded border border-[#1E2D42] text-[#94A3B8] hover:text-[#F8FAFC]"
              aria-label="Open admin menu"
            >
              <Menu className="h-4 w-4" />
            </button>
            <h1 className="text-sm sm:text-base font-bold text-[#F8FAFC] truncate">
              {pageTitleForPath(location.pathname)}
            </h1>
          </div>

          <div className="flex items-center gap-2 shrink-0">
            <Link
              to="/matches/demo"
              className="inline-flex items-center gap-1.5 h-8 px-2.5 rounded border border-[#FF4545]/40 bg-[#FF4545]/10 text-[#FF6B6B] text-[11px] font-semibold uppercase tracking-wider hover:bg-[#FF4545]/18 transition-colors"
            >
              <span className="h-1.5 w-1.5 rounded-full bg-[#FF4545] animate-live-pulse" aria-hidden="true" />
              <span className="hidden sm:inline">Live Demo</span>
            </Link>
          </div>
        </header>

        {/* Session Expired Notice */}
        {sessionExpired && (
          <div className="border-b border-amber-500/35 bg-amber-500/10 px-4 sm:px-6 py-2 flex items-center justify-between gap-3 text-xs text-amber-200">
            <span className="inline-flex items-center gap-2">
              <AlertCircle className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span>Your admin session expired. Sign in again to continue.</span>
            </span>
            <button
              type="button"
              onClick={dismissExpiredBanner}
              className="hover:text-white"
              aria-label="Dismiss"
            >
              <X className="h-4 w-4" />
            </button>
          </div>
        )}

        {/* Active Admin View */}
        <main className="flex-1 p-4 sm:p-6 max-w-6xl w-full">
          <Outlet />
        </main>
      </div>
    </div>
  )
}
