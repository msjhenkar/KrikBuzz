import { Link } from 'react-router-dom'
import { ArrowRight, Calendar } from 'lucide-react'
import { resolveTeamMeta } from '../../utils/cricket'
import { formatMatchDate, formatMatchStatus } from '../../utils/format'
import { Badge } from '../ui/Badge'
import { TeamMonogram } from './TeamMonogram'

export function MatchCard({ match }) {
  const isLive = match.status === 'live'
  const isCompleted = match.status === 'completed'
  const tone = isLive ? 'live' : isCompleted ? 'neutral' : 'secondary'

  const homeTeam = resolveTeamMeta(match.publicId, match.homeTeamId, true)
  const awayTeam = resolveTeamMeta(match.publicId, match.awayTeamId, false)

  return (
    <article className="border border-[#1E2D42] bg-[#111C2C] hover:border-[#2B3E59] rounded-md p-4 transition-colors flex flex-col justify-between gap-4">
      <div>
        <div className="flex items-center justify-between gap-2 mb-3.5">
          <Badge tone={tone} dot={isLive} pulse={isLive}>
            {formatMatchStatus(match.status)}
          </Badge>
          <span className="text-[11px] font-medium text-[#94A3B8] tabular">
            {match.format || 'Match'}{match.oversPerInnings ? ` · ${match.oversPerInnings} ov` : ''}
          </span>
        </div>

        <div className="space-y-2.5">
          <div className="flex items-center justify-between gap-3">
            <div className="flex items-center gap-2.5 min-w-0">
              <TeamMonogram shortName={homeTeam.shortName} size="sm" />
              <span className="text-sm font-semibold text-[#F8FAFC] truncate">{homeTeam.name}</span>
            </div>
            {match.winnerTeamId === match.homeTeamId && (
              <span className="text-[10px] font-semibold uppercase tracking-wide text-[#00C896]">Won</span>
            )}
          </div>
          <div className="flex items-center justify-between gap-3">
            <div className="flex items-center gap-2.5 min-w-0">
              <TeamMonogram shortName={awayTeam.shortName} size="sm" />
              <span className="text-sm font-semibold text-[#F8FAFC] truncate">{awayTeam.name}</span>
            </div>
            {match.winnerTeamId === match.awayTeamId && (
              <span className="text-[10px] font-semibold uppercase tracking-wide text-[#00C896]">Won</span>
            )}
          </div>
        </div>
      </div>

      <div className="pt-3 border-t border-[#1E2D42] flex items-center justify-between gap-2">
        <span className="inline-flex items-center gap-1.5 text-[11px] text-[#94A3B8]">
          <Calendar className="h-3.5 w-3.5 text-[#64748B]" aria-hidden="true" />
          <span>{isLive ? 'Streaming live' : formatMatchDate(match.startsAt)}</span>
        </span>
        <Link
          to={`/matches/${encodeURIComponent(match.publicId)}`}
          className="inline-flex items-center gap-1 text-xs font-semibold text-[#00C896] hover:underline"
        >
          <span>View Match</span>
          <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
        </Link>
      </div>
    </article>
  )
}
