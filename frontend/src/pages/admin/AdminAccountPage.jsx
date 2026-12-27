import { useEffect, useState } from 'react'
import { AlertTriangle, LogOut, RefreshCw, Shield, User } from 'lucide-react'
import { useAuth } from '../../context/AuthContext'
import { ADMIN_CAPABILITY_MATRIX } from '../../utils/admin'
import { decodeJwtExpiry } from '../../utils/format'
import { Badge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'

export function AdminAccountPage() {
  const { user, token, logout, refreshProfile } = useAuth()
  const [refreshing, setRefreshing] = useState(false)
  const [now, setNow] = useState(() => Date.now())

  useEffect(() => {
    const id = setInterval(() => setNow(Date.now()), 1000)
    return () => clearInterval(id)
  }, [])

  const expiryMs = decodeJwtExpiry(token)
  const remainingSec = expiryMs ? Math.max(0, Math.floor((expiryMs - now) / 1000)) : null
  const remainingLabel =
    remainingSec != null
      ? `${Math.floor(remainingSec / 60)}m ${String(remainingSec % 60).padStart(2, '0')}s`
      : '—'

  const handleRefresh = async () => {
    setRefreshing(true)
    await refreshProfile()
    setRefreshing(false)
  }

  const missingFeatures = ADMIN_CAPABILITY_MATRIX.filter((c) => c.status === 'missing')

  return (
    <div className="space-y-6">
      {/* Admin Profile */}
      <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md p-5 space-y-4">
        <div className="flex items-start justify-between gap-3 flex-wrap">
          <div className="flex items-center gap-3">
            <div className="h-10 w-10 rounded-md border border-[#00C896]/40 bg-[#00C896]/12 flex items-center justify-center">
              <User className="h-5 w-5 text-[#00C896]" aria-hidden="true" />
            </div>
            <div>
              <h2 className="text-base font-bold text-[#F8FAFC]">{user?.name}</h2>
              <p className="text-xs text-[#94A3B8]">{user?.email}</p>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <Button variant="secondary" size="sm" onClick={handleRefresh} disabled={refreshing}>
              <RefreshCw className={`h-3.5 w-3.5 ${refreshing ? 'animate-spin' : ''}`} aria-hidden="true" />
              <span>Refresh /me</span>
            </Button>
            <Button variant="danger" size="sm" onClick={logout}>
              <LogOut className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Sign out</span>
            </Button>
          </div>
        </div>

        <dl className="grid grid-cols-1 sm:grid-cols-3 gap-3 border-t border-[#1E2D42] pt-4 text-xs">
          <div>
            <dt className="text-[#64748B]">User ID</dt>
            <dd className="text-[#F8FAFC] font-bold tabular mt-0.5">#{user?.id}</dd>
          </div>
          <div>
            <dt className="text-[#64748B]">Role</dt>
            <dd className="mt-1">
              <Badge tone="secondary">
                <Shield className="h-3 w-3" aria-hidden="true" />
                <span>{user?.role}</span>
              </Badge>
            </dd>
          </div>
          <div>
            <dt className="text-[#64748B]">JWT Expires In</dt>
            <dd className="text-[#00C896] font-bold tabular mt-0.5">{remainingLabel}</dd>
          </div>
        </dl>
      </section>

      {/* Missing Backend Endpoints Report */}
      <section className="border border-amber-500/35 bg-amber-500/6 rounded-md p-5 space-y-4">
        <div className="flex items-start gap-3">
          <AlertTriangle className="h-5 w-5 text-amber-300 shrink-0 mt-0.5" aria-hidden="true" />
          <div>
            <h2 className="text-sm font-bold text-amber-200">
              Admin Features Waiting on Backend APIs
            </h2>
            <p className="text-xs text-[#94A3B8] mt-1 leading-relaxed">
              Per project guidelines, KrikBuzz does not mock unavailable admin mutations or fake
              password-change forms. Adding these endpoints in <code className="text-[#F8FAFC]">krikbuzz-backend</code> will unlock the remaining dashboards:
            </p>
          </div>
        </div>

        <ul className="divide-y divide-[#1E2D42] border border-[#1E2D42] bg-[#111C2C] rounded-md">
          {missingFeatures.map((item) => (
            <li key={item.feature} className="px-4 py-3 text-xs">
              <p className="font-semibold text-[#F8FAFC]">{item.feature}</p>
              <p className="text-[#94A3B8] mt-0.5">{item.note}</p>
            </li>
          ))}
        </ul>
      </section>
    </div>
  )
}
