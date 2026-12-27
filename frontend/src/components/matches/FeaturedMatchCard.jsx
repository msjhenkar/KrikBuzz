import { Link } from 'react-router-dom'
import { ArrowRight, Radio } from 'lucide-react'
import {
  calculateRequiredRunRate,
  calculateRunRate,
  deriveLiveStateFromBalls,
  formatRate,
  resolveTeamMeta,
} from '../../utils/cricket'
import { useBallStream } from '../../hooks/useBallStream'
import { Badge } from '../ui/Badge'
import { Button } from '../ui/Button'
import { ConnectionStatus } from '../ui/ConnectionStatus'
import { DeliveryBadge } from './DeliveryBadge'
import { TeamMonogram } from './TeamMonogram'

export function FeaturedMatchCard({ match }) {
  const publicId = match?.publicId || 'demo'
  const { balls, status: streamStatus, reconnectAttempt, reconnectNow } = useBallStream(publicId, {
    enabled: Boolean(match),
    preview: true,
  })

  const derived = deriveLiveStateFromBalls(balls, {
    oversPerInnings: match?.oversPerInnings || 20,
    matchPublicId: publicId,
  })

  // Score rows follow batting order, including when the away team opens.
  const awayFirst = match?.awayTeamId != null && derived.innings[0]?.battingTeamId === match.awayTeamId
  const firstTeam = resolveTeamMeta(match, !awayFirst)
  const secondTeam = resolveTeamMeta(match, awayFirst)

  const current = derived.currentInnings
  const prev = derived.previousInnings
  const crr = current ? calculateRunRate(current.runs, current.legalBalls) : null
  const rrr =
    current && current.target != null
      ? calculateRequiredRunRate(current.target, current.runs, current.legalBalls, current.ballLimit)
      : null
  const recentBalls = balls.slice(-8)

  const firstScore =
    prev && current ? `${prev.runs}/${prev.wickets} (${prev.overs})` : current ? `${current.runs}/${current.wickets} (${current.overs})` : '—'
  const secondScore =
    prev && current ? `${current.runs}/${current.wickets} (${current.overs})` : 'Yet to bat'

  return (
    <section
      className="border border-[#2B3E59] bg-[#111C2C] rounded-md overflow-hidden"
      aria-label="Featured live match"
    >
      {/* Header strip */}
      <div className="px-4 sm:px-6 py-3 border-b border-[#1E2D42] bg-[#0D1726] flex items-center justify-between gap-3 flex-wrap">
        <div className="flex items-center gap-2.5">
          <Badge tone="live" dot pulse>
            Demo preview
          </Badge>
          <span className="text-xs font-medium text-[#94A3B8]">
            {match?.format || 'T20'} · {match?.oversPerInnings || 20} Overs · Featured Demo Match
          </span>
        </div>
        <ConnectionStatus
          status={streamStatus}
          reconnectAttempt={reconnectAttempt}
          onReconnect={reconnectNow}
        />
      </div>

      {/* Main score layout */}
      <div className="px-4 sm:px-6 py-5 grid grid-cols-1 lg:grid-cols-12 gap-6 items-center">
        <div className="lg:col-span-7 space-y-4">
          <div className="space-y-3">
            <div className="flex items-center justify-between gap-4">
              <div className="flex items-center gap-3 min-w-0">
                <TeamMonogram shortName={firstTeam.shortName} active={Boolean(current && !prev)} size="lg" />
                <div className="min-w-0">
                  <p className="text-base font-bold text-[#F8FAFC] truncate">{firstTeam.name}</p>
                  <p className="text-xs text-[#94A3B8]">
                    {prev ? '1st Innings' : current ? 'Batting · 1st Innings' : 'First innings'}
                  </p>
                </div>
              </div>
              <p
                key={`home-${firstScore}`}
                className="text-2xl sm:text-3xl font-bold text-[#F8FAFC] tabular tracking-tight animate-score-flash rounded px-1"
              >
                {firstScore}
              </p>
            </div>

            <div className="h-px bg-[#1E2D42]" />

            <div className="flex items-center justify-between gap-4">
              <div className="flex items-center gap-3 min-w-0">
                <TeamMonogram shortName={secondTeam.shortName} active={Boolean(prev && current)} size="lg" />
                <div className="min-w-0">
                  <p className="text-base font-bold text-[#F8FAFC] truncate">{secondTeam.name}</p>
                  <p className="text-xs text-[#94A3B8]">
                    {prev && current
                      ? `Chasing ${current.target}`
                      : 'Bowling first'}
                  </p>
                </div>
              </div>
              <p
                key={`away-${secondScore}`}
                className={
                  prev && current
                    ? 'text-2xl sm:text-3xl font-bold text-[#F8FAFC] tabular tracking-tight animate-score-flash rounded px-1'
                    : 'text-sm font-medium text-[#64748B]'
                }
              >
                {secondScore}
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-x-5 gap-y-2 text-xs text-[#94A3B8] pt-1">
            <span>
              CRR <strong className="text-[#F8FAFC] tabular font-semibold ml-1">{formatRate(crr)}</strong>
            </span>
            {rrr != null && (
              <span>
                RRR <strong className="text-[#00C896] tabular font-semibold ml-1">{formatRate(rrr)}</strong>
              </span>
            )}
            {current?.target != null && (
              <span>
                Target <strong className="text-[#F8FAFC] tabular font-semibold ml-1">{current.target}</strong>
              </span>
            )}
            {current?.freeHit && <Badge tone="warning">Free Hit</Badge>}
            <span className="inline-flex items-center gap-1 text-[#64748B] tabular">
              <Radio className="h-3 w-3 text-[#00C896]" aria-hidden="true" />
              Seq #{derived.lastSeq}
            </span>
          </div>
        </div>

        <div className="lg:col-span-5 lg:border-l lg:border-[#1E2D42] lg:pl-6 flex flex-col justify-between gap-5">
          <div>
            <p className="text-[11px] font-semibold uppercase tracking-wider text-[#94A3B8] mb-2.5">
              Recent Deliveries
            </p>
            {recentBalls.length > 0 ? (
              <div className="flex flex-wrap items-center gap-1.5">
                {recentBalls.map((ball) => (
                  <DeliveryBadge key={ball.seq} ball={ball} />
                ))}
              </div>
            ) : (
              <p className="text-xs text-[#64748B]">
                {streamStatus === 'connecting'
                  ? 'Connecting to live ball stream…'
                  : 'Open the match to start the demo.'}
              </p>
            )}
          </div>

          <div className="flex flex-wrap items-center gap-2.5">
            <Link to={`/matches/${publicId}`} className="flex-1 sm:flex-initial">
              <Button variant="primary" size="lg" className="w-full sm:w-auto">
                <span>Watch demo</span>
                <ArrowRight className="h-4 w-4" aria-hidden="true" />
              </Button>
            </Link>
            <Link to={`/matches/${publicId}?tab=predictions`}>
              <Button variant="outline" size="lg">
                Predict Next Over
              </Button>
            </Link>
          </div>
        </div>
      </div>
    </section>
  )
}
