import { Link } from 'react-router-dom'
import {
  Activity,
  ArrowRight,
  CheckCircle2,
  Eye,
  MinusCircle,
  Play,
  Server,
} from 'lucide-react'
import { useHealthQuery, useMatchesQuery, useMatchScoreQuery } from '../../hooks/useMatchData'
import { useBallStream } from '../../hooks/useBallStream'
import { ADMIN_CAPABILITY_MATRIX } from '../../utils/admin'
import { deriveLiveStateFromBalls, resolveTeamMeta } from '../../utils/cricket'
import { Badge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { ConnectionStatus } from '../../components/ui/ConnectionStatus'
import { Skeleton } from '../../components/ui/Skeleton'

export function AdminOverviewPage() {
  const healthQuery = useHealthQuery()
  const matchesQuery = useMatchesQuery({ status: 'all', page: 0, size: 50 })
  const demoScoreQuery = useMatchScoreQuery('demo', { enabled: true })
  const demoStream = useBallStream('demo', { enabled: true })

  const matches = matchesQuery.data?.content || []
  const liveCount = matches.filter((m) => m.status === 'live').length
  const upcomingCount = matches.filter((m) => m.status === 'scheduled').length
  const completedCount = matches.filter((m) => m.status === 'completed').length

  const demoMatch = matches.find((m) => m.publicId === 'demo') || null
  const derivedDemo = deriveLiveStateFromBalls(demoStream.balls, {
    oversPerInnings: demoMatch?.oversPerInnings || 20,
    matchPublicId: 'demo',
  })
  const authInnings = demoScoreQuery.data?.innings || []
  const currentDemoInnings =
    (authInnings.length > 0 ? authInnings[authInnings.length - 1] : null) ||
    derivedDemo.currentInnings
  const home = resolveTeamMeta('demo', demoMatch?.homeTeamId, true)
  const away = resolveTeamMeta('demo', demoMatch?.awayTeamId, false)

  const backendUp = healthQuery.data?.status === 'ok'

  return (
    <div className="space-y-6">
      {/* KPI strip */}
      <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
        <div className="border border-[#1E2D42] bg-[#111C2C] rounded-md p-4">
          <p className="text-[11px] font-medium text-[#94A3B8] flex items-center gap-1.5">
            <Server className="h-3.5 w-3.5 text-[#00C896]" aria-hidden="true" />
            <span>Backend API</span>
          </p>
          <div className="mt-2">
            {healthQuery.isLoading ? (
              <Skeleton className="h-6 w-16" />
            ) : (
              <Badge tone={backendUp ? 'primary' : 'live'} dot>
                {backendUp ? 'Healthy' : 'Unreachable'}
              </Badge>
            )}
          </div>
        </div>

        <div className="border border-[#1E2D42] bg-[#111C2C] rounded-md p-4">
          <p className="text-[11px] font-medium text-[#94A3B8]">Live Matches</p>
          <p className="text-2xl font-bold text-[#F8FAFC] tabular mt-1">
            {matchesQuery.isLoading ? '—' : liveCount}
          </p>
          <p className="text-[11px] text-[#64748B] tabular mt-0.5">{matches.length} total fixtures</p>
        </div>

        <div className="border border-[#1E2D42] bg-[#111C2C] rounded-md p-4">
          <p className="text-[11px] font-medium text-[#94A3B8]">Upcoming</p>
          <p className="text-2xl font-bold text-[#F8FAFC] tabular mt-1">
            {matchesQuery.isLoading ? '—' : upcomingCount}
          </p>
          <p className="text-[11px] text-[#64748B] mt-0.5">Scheduled</p>
        </div>

        <div className="border border-[#1E2D42] bg-[#111C2C] rounded-md p-4">
          <p className="text-[11px] font-medium text-[#94A3B8]">Completed</p>
          <p className="text-2xl font-bold text-[#F8FAFC] tabular mt-1">
            {matchesQuery.isLoading ? '—' : completedCount}
          </p>
          <p className="text-[11px] text-[#64748B] mt-0.5">Finalized</p>
        </div>
      </div>

      {/* Live Demo Snapshot + Quick Actions */}
      <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md overflow-hidden">
        <div className="px-4 py-3 border-b border-[#1E2D42] bg-[#0D1726] flex items-center justify-between gap-2 flex-wrap">
          <div className="flex items-center gap-2">
            <Badge tone="live" dot pulse>
              Demo Live
            </Badge>
            <span className="text-xs font-semibold text-[#F8FAFC]">
              {home.name} vs {away.name}
            </span>
          </div>
          <ConnectionStatus
            status={demoStream.status}
            reconnectAttempt={demoStream.reconnectAttempt}
            onReconnect={demoStream.reconnectNow}
          />
        </div>

        <div className="p-4 flex flex-wrap items-center justify-between gap-4">
          <div>
            <p className="text-3xl font-extrabold text-[#F8FAFC] tabular">
              {currentDemoInnings
                ? `${currentDemoInnings.runs}/${currentDemoInnings.wickets}`
                : '—/—'}{' '}
              <span className="text-lg font-semibold text-[#94A3B8]">
                ({currentDemoInnings ? currentDemoInnings.overs : '0.0'})
              </span>
            </p>
            <p className="text-xs text-[#94A3B8] mt-1 tabular">
              Innings {currentDemoInnings?.inningsNumber ?? '—'} · Seq #
              {Math.max(demoStream.lastSeq || 0, demoScoreQuery.data?.lastSeq || 0)}
              {currentDemoInnings?.target != null ? ` · Target ${currentDemoInnings.target}` : ''}
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2.5">
            <Link to="/admin/scoring">
              <Button variant="primary" size="md">
                <Activity className="h-4 w-4" aria-hidden="true" />
                <span>Manual Scorer</span>
              </Button>
            </Link>
            <Link to="/admin/simulation">
              <Button variant="secondary" size="md">
                <Play className="h-4 w-4" aria-hidden="true" />
                <span>Demo Simulator</span>
              </Button>
            </Link>
            <Link to="/admin/monitor">
              <Button variant="outline" size="md">
                <Eye className="h-4 w-4" aria-hidden="true" />
                <span>Live Monitor</span>
              </Button>
            </Link>
          </div>
        </div>
      </section>

      {/* Backend Admin Capability Matrix */}
      <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md overflow-hidden">
        <div className="px-4 py-3 border-b border-[#1E2D42] flex items-center justify-between gap-2">
          <div>
            <h2 className="text-sm font-semibold text-[#F8FAFC]">Backend Admin Capability Matrix</h2>
            <p className="text-[11px] text-[#94A3B8] mt-0.5">
              Audited directly against <code className="text-[#F8FAFC]">krikbuzz-backend/</code> controllers and <code className="text-[#F8FAFC]">SecurityConfig.java</code>
            </p>
          </div>
          <Link
            to="/admin/account"
            className="text-xs font-medium text-[#00C896] hover:underline inline-flex items-center gap-1"
          >
            <span>Details</span>
            <ArrowRight className="h-3 w-3" aria-hidden="true" />
          </Link>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="border-b border-[#1E2D42] bg-[#0D1726] text-[10px] uppercase tracking-wider text-[#64748B]">
              <tr>
                <th className="px-4 py-2.5 font-semibold">Capability</th>
                <th className="px-3 py-2.5 font-semibold">Status</th>
                <th className="px-4 py-2.5 font-semibold">Backend Endpoint</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#1E2D42]">
              {ADMIN_CAPABILITY_MATRIX.map((row) => (
                <tr key={row.feature} className="hover:bg-[#162336]/40">
                  <td className="px-4 py-2.5 font-medium text-[#F8FAFC] whitespace-nowrap">
                    {row.feature}
                  </td>
                  <td className="px-3 py-2.5 whitespace-nowrap">
                    {row.status === 'available' ? (
                      <Badge tone="primary">
                        <CheckCircle2 className="h-3 w-3" aria-hidden="true" />
                        <span>Live</span>
                      </Badge>
                    ) : row.status === 'readonly' ? (
                      <Badge tone="secondary">
                        <Eye className="h-3 w-3" aria-hidden="true" />
                        <span>Read-only</span>
                      </Badge>
                    ) : (
                      <Badge tone="neutral">
                        <MinusCircle className="h-3 w-3" aria-hidden="true" />
                        <span>Missing API</span>
                      </Badge>
                    )}
                  </td>
                  <td className="px-4 py-2.5 text-[#94A3B8] font-mono text-[11px]">
                    {row.endpoint}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  )
}
