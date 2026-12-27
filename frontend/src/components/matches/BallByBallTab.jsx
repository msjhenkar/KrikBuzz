import { SourceBadge } from './SourceBadge'
import { useEffect, useMemo, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { apiRequest } from '../../api/client'
import { RefreshCw } from 'lucide-react'
import { fetchRunDeliveries } from '../../api/matches'
import {
  formatOverBallPosition,
  formatWicketType,
  getDeliveryExtras,
  getDeliveryTotalRuns,
  groupDeliveriesByOver,
} from '../../utils/cricket'
import { cn } from '../../utils/format'
import { Button } from '../ui/Button'
import { StateNotice } from '../ui/StateNotice'
import { DeliveryBadge } from './DeliveryBadge'

const FILTERS = [
  { id: 'all', label: 'All Balls' },
  { id: 'wickets', label: 'Wickets' },
  { id: 'boundaries', label: 'Boundaries' },
  { id: 'extras', label: 'Extras' },
]

function describeBall(ball) {
  const parts = []
  if (ball.dismissedPlayerId != null || ball.wicketType) {
    parts.push(`Wicket (${formatWicketType(ball.wicketType) || 'Dismissed'})`)
  } else if (ball.batRuns === 6) {
    parts.push('Six runs off the bat')
  } else if (ball.batRuns === 4) {
    parts.push('Boundary four')
  } else if (ball.batRuns > 0) {
    parts.push(`${ball.batRuns} run${ball.batRuns > 1 ? 's' : ''} off the bat`)
  } else if (getDeliveryExtras(ball) === 0) {
    parts.push('Dot ball, no run')
  }

  if (ball.wides > 0) parts.push(`${ball.wides} wide${ball.wides > 1 ? 's' : ''}`)
  if (ball.noBalls > 0) parts.push(`${ball.noBalls} no-ball${ball.noBalls > 1 ? 's' : ''}`)
  if (ball.byes > 0) parts.push(`${ball.byes} bye${ball.byes > 1 ? 's' : ''}`)
  if (ball.legByes > 0) parts.push(`${ball.legByes} leg bye${ball.legByes > 1 ? 's' : ''}`)
  if (ball.penaltyRuns > 0) parts.push(`${ball.penaltyRuns} penalty run${ball.penaltyRuns > 1 ? 's' : ''}`)

  return parts.join(' · ')
}

export function BallByBallTab({ publicId, balls, runNumber, setCommentary }) {
  const [commentaryOn, setCommentaryOn] = useState(false)
  useEffect(() => {
    setCommentary(commentaryOn)
    return () => setCommentary(false)
  }, [commentaryOn, setCommentary])

  const [filter, setFilter] = useState('all')
  const [showCount, setShowCount] = useState(12)
  const [archive, setArchive] = useState(null)
  const [loadingHistory, setLoadingHistory] = useState(false)
  const [historyError, setHistoryError] = useState('')

  const displayedBalls = archive?.balls ?? balls
  const displayedRun = archive?.runNumber ?? runNumber

  const filteredBalls = useMemo(() => {
    if (filter === 'all') return displayedBalls
    if (filter === 'wickets') {
      return displayedBalls.filter((b) => b.dismissedPlayerId != null || Boolean(b.wicketType))
    }
    if (filter === 'boundaries') {
      return displayedBalls.filter((b) => (b.batRuns === 4 || b.batRuns === 6) && !b.wides)
    }
    if (filter === 'extras') {
      return displayedBalls.filter((b) => getDeliveryExtras(b) > 0)
    }
    return displayedBalls
  }, [displayedBalls, filter])

  const overGroups = useMemo(() => groupDeliveriesByOver(filteredBalls), [filteredBalls])
  const visibleGroups = overGroups.slice(0, showCount)

  const since = Math.max(0, (visibleGroups.at(-1)?.balls[0]?.seq ?? balls[0]?.seq ?? 1) - 1)
  const feed = useQuery({
    queryKey: ['commentary', publicId, since],
    queryFn: ({ signal }) => apiRequest('/api/matches/' + encodeURIComponent(publicId) +
      '/commentary?since=' + since, { signal }),
    enabled: commentaryOn && balls.length > 0,
    refetchInterval: commentaryOn ? 2000 : false,
  })
  const lines = new Map(feed.data?.lines.map((row) => [row.seq, row.commentary]))
  const liveRecap = feed.data?.liveRecaps?.[0]
  const recap = feed.data?.recaps[0]

  const showRun = (run) => {
    setArchive(run)
    setCommentaryOn(false)
    setShowCount(12)
    setFilter('all')
    setHistoryError('')
  }

  const loadEarlier = async () => {
    setLoadingHistory(true)
    setHistoryError('')
    try {
      const page = await fetchRunDeliveries(publicId, { beforeRun: displayedRun })
      if (page.runNumber) showRun(page)
      else setHistoryError('No earlier matches available.')
    } catch (err) {
      setHistoryError(err?.message || 'Could not load the previous match.')
    } finally {
      setLoadingHistory(false)
    }
  }

  return (
    <div className="space-y-4">
      {archive ? (
        <div className="flex items-center justify-between gap-3 rounded-md border border-amber-800 p-3">
          <p role="status" className="text-sm text-amber-200">
            Past match #{archive.runId}. The scoreboard above stays live.
          </p>
          <Button size="sm" disabled={loadingHistory} onClick={() => showRun(null)}>Back to live</Button>
        </div>
      ) : (
      <div className="flex items-center justify-between gap-3 rounded-md border border-slate-700 p-3">
        <div>
          <h3 className="text-sm font-semibold">Local commentary</h3>
          <p className="text-xs text-slate-400" id="commentary-hint">
            {commentaryOn ? 'Local delivery updates and innings summaries with AI when available.' : 'Showing delivery details only.'}
          </p>
        </div>
        <button type="button" role="switch" aria-checked={commentaryOn}
          aria-label="Local commentary" aria-describedby="commentary-hint"
          className={cn('shrink-0 rounded-full px-5 py-2 font-semibold text-sm',
            commentaryOn ? 'bg-emerald-400 text-slate-950' : 'bg-slate-700 text-white')}
          onClick={() => setCommentaryOn((value) => !value)}>
          {commentaryOn ? 'On' : 'Off'}
        </button>
      </div>
      )}
      {/* Controls */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-1.5 flex-wrap" role="group" aria-label="Filter deliveries">
          {FILTERS.map((item) => (
            <button
              key={item.id}
              type="button"
              onClick={() => setFilter(item.id)}
              className={cn(
                'h-8 px-3 rounded border text-xs font-medium transition-colors',
                filter === item.id
                  ? 'border-[#00C896] bg-[#00C896]/12 text-[#00C896]'
                  : 'border-[#1E2D42] bg-[#111C2C] text-[#94A3B8] hover:text-[#F8FAFC]'
              )}
            >
              {item.label}
            </button>
          ))}
        </div>

        <Button
          variant="secondary"
          size="sm"
          onClick={loadEarlier}
          disabled={loadingHistory || displayedRun <= 1}
        >
          <RefreshCw className={cn('h-3.5 w-3.5', loadingHistory && 'animate-spin')} aria-hidden="true" />
          <span>{loadingHistory ? 'Loading...' : displayedRun === 1 ? 'No earlier matches' : 'Load previous match'}</span>
        </Button>
      </div>

      {commentaryOn && !archive && liveRecap && (
        <aside aria-live="polite" className="rounded-md border border-sky-800 bg-sky-950/30 p-4 text-sm">
          <h3 className="font-bold text-sky-300">
            Current innings after {liveRecap.overs} overs
          </h3>
          <p className="my-2">{liveRecap.summary}</p>
          <div className="mb-2"><SourceBadge source={liveRecap.source} /></div>
          <p className="mt-1 text-xs text-slate-400">Updates every 5 completed overs during a live innings.</p>
        </aside>
      )}

      {commentaryOn && recap && (
        <aside className="rounded-md border border-emerald-800 bg-emerald-950/30 p-4 text-sm">
          <h3 className="font-bold text-emerald-300">Last completed innings</h3>
          <p className="my-2">{recap.summary}</p>
          <div className="mb-2"><SourceBadge source={recap.source} /></div>
          <ul className="flex gap-4 flex-wrap text-xs text-slate-300">
            {recap.highlights.map((item) => <li key={item}>{item}</li>)}
          </ul>
        </aside>
      )}
      {commentaryOn && feed.isError && <p role="status">Commentary unavailable. Showing delivery details.</p>}

      {historyError && (
        <p role="alert" className="text-xs text-[#FF6B6B]">{historyError}</p>
      )}

      {/* Legend */}
      <div className="flex flex-wrap items-center gap-x-4 gap-y-2 text-[11px] text-[#94A3B8]">
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-sm bg-[#0D1726] border border-[#1E2D42]" /> Dot
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-sm bg-[#1A293F] border border-[#2B3E59]" /> Runs
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-sm bg-[#3B82F6]" /> Four
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-sm bg-[#00C896]" /> Six
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-sm bg-[#FF4545]" /> Wicket
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-sm bg-amber-500/40 border border-amber-500/60" /> Extra
        </span>
      </div>

      {visibleGroups.length === 0 ? (
        <StateNotice
          title={filter === 'all' ? 'Waiting for deliveries' : `No ${filter} found`}
          description={
            filter === 'all'
              ? 'New balls stream automatically from the backend WebSocket as they are bowled.'
              : 'Try switching back to All Balls to inspect the complete feed.'
          }
        />
      ) : (
        <div className="space-y-4">
          {visibleGroups.map((group) => (
            <section
              key={group.key}
              className="border border-[#1E2D42] bg-[#111C2C] rounded-md overflow-hidden"
            >
              <header className="px-4 py-2.5 border-b border-[#1E2D42] bg-[#0D1726] flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-3 flex-wrap">
                  <span className="text-xs font-bold text-[#F8FAFC] tabular">
                    Innings {group.balls[0].inningsNumber} &middot; Over {group.overNumber}
                  </span>
                  <div className="flex items-center gap-1 flex-wrap">
                    {group.balls.map((b) => (
                      <DeliveryBadge key={b.seq} ball={b} size="sm" />
                    ))}
                  </div>
                </div>
                <div className="text-xs text-[#94A3B8] tabular flex items-center gap-3">
                  <span>
                    <strong className="text-[#F8FAFC]">{group.runs}</strong> runs
                  </span>
                  {group.wickets > 0 && (
                    <span className="text-[#FF6B6B] font-semibold">
                      {group.wickets} wkt{group.wickets > 1 ? 's' : ''}
                    </span>
                  )}
                  <span className="text-[#64748B]">{group.legalBalls}/6 legal</span>
                </div>
              </header>

              <ul className="divide-y divide-[#1E2D42]">
                {[...group.balls].reverse().map((ball) => {
                  const total = getDeliveryTotalRuns(ball)
                  return (
                    <li
                      key={ball.seq}
                      className="px-4 py-3 flex items-center justify-between gap-4 hover:bg-[#162336]/40 transition-colors"
                    >
                      <div className="flex items-center gap-3 min-w-0">
                        <span className="w-10 text-xs font-semibold text-[#94A3B8] tabular shrink-0">
                          {formatOverBallPosition(ball)}
                        </span>
                        <DeliveryBadge ball={ball} />
                        <div className="min-w-0">
                          <p className="text-sm text-[#F8FAFC] font-medium break-words">
                            {(commentaryOn && lines.get(ball.seq)) || describeBall(ball)}
                          </p>
                          <p className="text-[11px] text-[#64748B] tabular">
                            Seq #{ball.seq} · {total} run{total === 1 ? '' : 's'}
                            {ball.legal ? '' : ' · Illegal delivery (re-bowled)'}
                          </p>
                        </div>
                      </div>
                      <div className="text-right shrink-0 tabular">
                        <p className="text-xs font-bold text-[#F8FAFC]">
                          {ball.scoreAfter}/{ball.wicketsAfter}
                        </p>
                      </div>
                    </li>
                  )
                })}
              </ul>
            </section>
          ))}

          {overGroups.length > showCount && (
            <div className="flex justify-center pt-1">
              <Button
                variant="secondary"
                size="sm"
                onClick={() => setShowCount((n) => n + 12)}
              >
                Show more overs ({overGroups.length - showCount} remaining)
              </Button>
            </div>
          )}
        </div>
      )}
    </div>
  )
}
