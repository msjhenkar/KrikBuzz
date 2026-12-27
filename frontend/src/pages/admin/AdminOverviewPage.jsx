import { useQuery } from '@tanstack/react-query'
import { apiRequest } from '../../api/client'
import { Link } from 'react-router-dom'
import {
  Activity,
  Eye,
  Play,
  Server,
} from 'lucide-react'
import { useHealthQuery, useMatchesQuery, useMatchScoreQuery } from '../../hooks/useMatchData'
import { useBallStream } from '../../hooks/useBallStream'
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
  const home = resolveTeamMeta(demoMatch, true)
  const away = resolveTeamMeta(demoMatch, false)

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

      <AiUsagePanel />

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
    </div>
  )
}

function AiUsagePanel() {
  const { data, isError, isLoading } = useQuery({
    queryKey: ['admin', 'ai-usage'],
    queryFn: ({ signal }) => apiRequest('/api/admin/ai-usage', { signal }),
    refetchInterval: 30000,
  })

  return (
    <section aria-label="AI usage" className="rounded-md border border-[#1E2D42] bg-[#111C2C] p-4 space-y-3">
      <div className="flex items-center justify-between gap-2 flex-wrap">
        <h2 className="text-sm font-semibold text-slate-100">AI usage today</h2>
        <span className="text-xs text-slate-400">Daily budget resets at 00:00 UTC</span>
      </div>
      {isLoading && <Skeleton className="h-12 w-full" />}
      {isError && <p role="status" className="text-xs text-amber-300">Could not refresh AI usage.</p>}
      {data && (
        <>
          <div className="flex flex-wrap items-center justify-between gap-2 text-sm tabular-nums">
            <span>{data.used} / {data.limit} requests used</span>
            <Badge tone={data.remaining ? 'primary' : 'warning'}>{data.remaining} remaining</Badge>
          </div>
          <div className="rounded-full bg-slate-700 h-2 overflow-hidden">
            <div className={data.remaining ? 'h-full bg-emerald-400' : 'h-full bg-amber-400'}
              style={{ width: (data.limit ? Math.min(100, data.used * 100 / data.limit) : 0) + '%' }} />
          </div>
          <dl className="flex flex-wrap gap-x-6 gap-y-2 text-xs text-slate-400">
            {Object.entries({ 'Q&A': data.questions, 'Innings summaries': data.summaries, Moderation: data.moderation })
              .map(([label, count]) => (
                <div key={label} className="flex gap-2">
                  <dt>{label}</dt><dd className="font-semibold text-slate-100">{count}</dd>
                </div>
              ))}
          </dl>
          <p className="text-xs text-slate-400">Includes failed provider attempts. Local processing uses no requests.</p>
        </>
      )}
    </section>
  )
}
