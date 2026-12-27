import { Link } from 'react-router-dom'
import { ArrowLeft, Radio } from 'lucide-react'
import {
  calculateRequiredRunRate,
  calculateRunRate,
  formatBallsRemaining,
  formatRate,
  getMatchSituationText,
} from '../../utils/cricket'
import { formatMatchStatus } from '../../utils/format'
import { Badge } from '../ui/Badge'
import { ConnectionStatus } from '../ui/ConnectionStatus'
import { DeliveryBadge } from './DeliveryBadge'
import { TeamMonogram } from './TeamMonogram'

export function MatchHeader({
  publicId,
  matchMeta,
  homeTeam,
  awayTeam,
  currentInnings,
  previousInnings,
  recentBalls,
  streamStatus,
  reconnectAttempt,
  onReconnect,
  lastSeq,
  lastProcessingMs,
  activeRunId,
}) {
  const status = matchMeta?.status || (streamStatus === 'live' ? 'live' : 'live')
  const isLive = status === 'live'

  const battingTeam =
    currentInnings?.battingTeamId === homeTeam.id
      ? homeTeam
      : currentInnings?.battingTeamId === awayTeam.id
        ? awayTeam
        : currentInnings?.inningsNumber === 2
          ? awayTeam
          : homeTeam
  const bowlingTeam = battingTeam === homeTeam ? awayTeam : homeTeam
  const tossWinner = matchMeta?.tossWinnerId === homeTeam.id ? homeTeam : awayTeam

  const crr = currentInnings ? calculateRunRate(currentInnings.runs, currentInnings.legalBalls) : null
  const rrr =
    currentInnings && currentInnings.target != null
      ? calculateRequiredRunRate(
          currentInnings.target,
          currentInnings.runs,
          currentInnings.legalBalls,
          currentInnings.ballLimit
        )
      : null
  const ballsLeft =
    currentInnings && currentInnings.ballLimit != null
      ? formatBallsRemaining(currentInnings.ballLimit, currentInnings.legalBalls)
      : null

  const situation = getMatchSituationText({
    currentInnings,
    previousInnings,
    battingName: battingTeam.name,
    bowlingName: bowlingTeam.name,
    status,
    winnerTeamName:
      matchMeta?.winnerTeamId === homeTeam.id
        ? homeTeam.name
        : matchMeta?.winnerTeamId === awayTeam.id
          ? awayTeam.name
          : null,
  })

  return (
    <section className="border-b border-[#1E2D42] bg-[#111C2C]" aria-label="Live scoreboard">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 pt-4 pb-5">
        {/* Top metadata row */}
        <div className="flex items-center justify-between gap-3 flex-wrap mb-4">
          <div className="flex items-center gap-3 min-w-0">
            <Link
              to="/matches"
              className="inline-flex items-center gap-1 text-xs font-medium text-[#94A3B8] hover:text-[#F8FAFC] transition-colors"
            >
              <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Matches</span>
            </Link>
            <span className="text-[#2B3E59]" aria-hidden="true">|</span>
            <Badge tone={isLive ? 'live' : status === 'completed' ? 'neutral' : 'secondary'} dot={isLive} pulse={isLive}>
              {formatMatchStatus(status)}
            </Badge>
            <span className="text-xs font-medium text-[#94A3B8] truncate">
              {matchMeta?.format || 'T20'}{matchMeta?.oversPerInnings ? ` · ${matchMeta.oversPerInnings} Overs` : ''}
              {activeRunId != null ? ` · Run #${activeRunId}` : ''}
            </span>
          </div>

          <div className="flex items-center gap-2.5">
            {lastProcessingMs != null && (
              <span
                className="hidden sm:inline-flex items-center gap-1 text-[11px] text-[#64748B] tabular"
                title="Client frame processing latency"
              >
                <Radio className="h-3 w-3 text-[#00C896]" aria-hidden="true" />
                {lastProcessingMs}ms
              </span>
            )}
            <ConnectionStatus
              status={streamStatus}
              reconnectAttempt={reconnectAttempt}
              onReconnect={onReconnect}
            />
          </div>
        </div>

        {/* Scoreboard Grid */}
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-end">
          {/* Primary Score Column */}
          <div className="lg:col-span-7">
            <div className="flex items-center gap-3 mb-2">
              <TeamMonogram shortName={battingTeam.shortName} active size="md" />
              <div className="min-w-0">
                <h1 className="text-lg sm:text-xl font-bold text-[#F8FAFC] tracking-tight truncate">
                  {homeTeam.name} <span className="text-[#64748B] font-normal">vs</span> {awayTeam.name}
                </h1>
                <p className="text-xs text-[#94A3B8]">
                  {currentInnings
                    ? `Innings ${currentInnings.inningsNumber} · ${battingTeam.name} batting`
                    : `Match ID: ${publicId}`}
                </p>
              </div>
            </div>

            <div className="flex flex-wrap items-baseline gap-x-4 gap-y-1 mt-3">
              <span
                key={`score-${currentInnings?.runs}-${currentInnings?.wickets}-${currentInnings?.legalBalls}`}
                className="text-4xl sm:text-5xl font-extrabold tracking-tight text-[#F8FAFC] tabular animate-score-flash rounded px-0.5"
              >
                {currentInnings ? `${currentInnings.runs}/${currentInnings.wickets}` : '—/—'}
              </span>
              <span className="text-xl sm:text-2xl font-semibold text-[#94A3B8] tabular">
                ({currentInnings ? currentInnings.overs : '0.0'})
              </span>
              {currentInnings?.freeHit && <Badge tone="warning">Free Hit</Badge>}
            </div>

            {previousInnings && (
              <p className="text-xs text-[#94A3B8] mt-1.5 tabular">
                {bowlingTeam.shortName}: <strong className="text-[#F8FAFC]">{previousInnings.runs}/{previousInnings.wickets}</strong> ({previousInnings.overs})
                {currentInnings?.target != null && (
                  <> · Target <strong className="text-[#F8FAFC]">{currentInnings.target}</strong></>
                )}
              </p>
            )}

            <p className="text-sm font-medium text-[#00C896] mt-2">{situation}</p>
            {matchMeta?.tossDecision && (
              <p className="mt-1 text-xs text-slate-400">
                {tossWinner.name} won the toss and chose to {matchMeta.tossDecision}.
              </p>
            )}
          </div>

          {/* Metrics & Recent Deliveries */}
          <div className="lg:col-span-5 space-y-4">
            <div className="grid grid-cols-3 sm:grid-cols-4 gap-2 border border-[#1E2D42] bg-[#0B1422] rounded-md p-3">
              <div>
                <p className="text-[10px] font-semibold uppercase tracking-wider text-[#64748B]">CRR</p>
                <p className="text-base font-bold text-[#F8FAFC] tabular mt-0.5">{formatRate(crr)}</p>
              </div>
              <div>
                <p className="text-[10px] font-semibold uppercase tracking-wider text-[#64748B]">RRR</p>
                <p className="text-base font-bold text-[#00C896] tabular mt-0.5">{formatRate(rrr)}</p>
              </div>
              <div>
                <p className="text-[10px] font-semibold uppercase tracking-wider text-[#64748B]">
                  {ballsLeft != null ? 'Balls Left' : 'Overs'}
                </p>
                <p className="text-base font-bold text-[#F8FAFC] tabular mt-0.5">
                  {ballsLeft != null ? ballsLeft : currentInnings?.overs || '0.0'}
                </p>
              </div>
              <div className="hidden sm:block">
                <p className="text-[10px] font-semibold uppercase tracking-wider text-[#64748B]">Seq</p>
                <p className="text-base font-bold text-[#94A3B8] tabular mt-0.5">#{lastSeq}</p>
              </div>
            </div>

            <div>
              <p className="text-[11px] font-semibold uppercase tracking-wider text-[#94A3B8] mb-2">
                Last {Math.min(10, recentBalls.length || 0)} Deliveries
              </p>
              {recentBalls.length > 0 ? (
                <div className="flex flex-wrap items-center gap-1.5">
                  {recentBalls.slice(-10).map((ball) => (
                    <DeliveryBadge key={ball.seq} ball={ball} size="sm" />
                  ))}
                </div>
              ) : (
                <p className="text-xs text-[#64748B]">No deliveries recorded yet for this session.</p>
              )}
            </div>
          </div>
        </div>
      </div>
    </section>
  )
}
