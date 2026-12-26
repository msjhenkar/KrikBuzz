import { ArrowRight, Lock, Radio, ShieldCheck, Target, Trophy } from 'lucide-react'
import {
  calculateRequiredRunRate,
  calculateRunRate,
  formatOverBallPosition,
  formatRate,
  formatWicketType,
  getDeliveryExtras,
  getDeliveryTotalRuns,
  groupDeliveriesByOver,
} from '../../utils/cricket'
import { Badge } from '../ui/Badge'
import { Button } from '../ui/Button'
import { DeliveryBadge } from './DeliveryBadge'

export function OverviewTab({
  currentInnings,
  previousInnings,
  inningsBalls,
  board,
  homeTeam,
  awayTeam,
  scorecard,
  streamStatus,
  lastSeq,
  onSelectTab,
  isAuthenticated,
}) {
  const overGroups = groupDeliveriesByOver(inningsBalls)
  const latestOver = overGroups[0] || null
  const recentSix = [...inningsBalls].slice(-12).reverse()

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

  const activeScorecardInnings = scorecard?.innings?.[scorecard.innings.length - 1] || null

  const wicketsCount = inningsBalls.filter((b) => b.dismissedPlayerId != null || b.wicketType).length
  const foursCount = inningsBalls.filter((b) => b.batRuns === 4 && !b.wides).length
  const sixesCount = inningsBalls.filter((b) => b.batRuns === 6 && !b.wides).length
  const extrasTotal = inningsBalls.reduce((sum, b) => sum + getDeliveryExtras(b), 0)

  return (
    <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
      {/* Left main column */}
      <div className="lg:col-span-8 space-y-6">
        {/* Current Innings Summary */}
        <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md">
          <div className="px-4 py-3 border-b border-[#1E2D42] flex items-center justify-between gap-2">
            <h2 className="text-sm font-semibold text-[#F8FAFC]">Current Innings Summary</h2>
            {currentInnings && (
              <span className="text-xs text-[#94A3B8] tabular">
                Innings {currentInnings.inningsNumber} · Over {latestOver?.overNumber || 1}
              </span>
            )}
          </div>

          <div className="p-4 grid grid-cols-2 sm:grid-cols-4 gap-4">
            <div>
              <p className="text-[11px] text-[#94A3B8]">Score</p>
              <p className="text-xl font-bold text-[#F8FAFC] tabular mt-0.5">
                {currentInnings ? `${currentInnings.runs}/${currentInnings.wickets}` : '—'}
              </p>
              <p className="text-[11px] text-[#64748B] tabular">
                {currentInnings ? `${currentInnings.overs} overs` : 'No balls yet'}
              </p>
            </div>
            <div>
              <p className="text-[11px] text-[#94A3B8]">Run Rate</p>
              <p className="text-xl font-bold text-[#F8FAFC] tabular mt-0.5">{formatRate(crr)}</p>
              <p className="text-[11px] text-[#64748B] tabular">
                {rrr != null ? `Req ${formatRate(rrr)}` : '1st innings'}
              </p>
            </div>
            <div>
              <p className="text-[11px] text-[#94A3B8]">Boundaries</p>
              <p className="text-xl font-bold text-[#F8FAFC] tabular mt-0.5">
                {foursCount}<span className="text-xs font-medium text-[#64748B]">×4</span>{' '}
                {sixesCount}<span className="text-xs font-medium text-[#64748B]">×6</span>
              </p>
              <p className="text-[11px] text-[#64748B] tabular">{extrasTotal} extras</p>
            </div>
            <div>
              <p className="text-[11px] text-[#94A3B8]">Wickets</p>
              <p className="text-xl font-bold text-[#F8FAFC] tabular mt-0.5">{wicketsCount}</p>
              <p className="text-[11px] text-[#64748B] tabular">
                {currentInnings?.target != null ? `Target ${currentInnings.target}` : 'Setting total'}
              </p>
            </div>
          </div>

          {latestOver && (
            <div className="px-4 py-3 border-t border-[#1E2D42] bg-[#0D1726] flex flex-wrap items-center justify-between gap-3">
              <div className="flex items-center gap-3 flex-wrap">
                <span className="text-xs font-semibold text-[#94A3B8] tabular">
                  Over {latestOver.overNumber}
                </span>
                <div className="flex items-center gap-1.5 flex-wrap">
                  {latestOver.balls.map((ball) => (
                    <DeliveryBadge key={ball.seq} ball={ball} size="sm" />
                  ))}
                </div>
              </div>
              <span className="text-xs text-[#94A3B8] tabular">
                <strong className="text-[#F8FAFC]">{latestOver.runs}</strong> runs · {latestOver.legalBalls}/6 legal
              </span>
            </div>
          )}
        </section>

        {/* Active Batters / Bowler snapshot when authenticated scorecard is available */}
        {activeScorecardInnings && (
          <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md overflow-hidden">
            <div className="px-4 py-3 border-b border-[#1E2D42] flex items-center justify-between">
              <h2 className="text-sm font-semibold text-[#F8FAFC]">At the Crease</h2>
              <button
                type="button"
                onClick={() => onSelectTab('scorecard')}
                className="text-xs font-medium text-[#00C896] hover:underline inline-flex items-center gap-1"
              >
                <span>Full Scorecard</span>
                <ArrowRight className="h-3 w-3" aria-hidden="true" />
              </button>
            </div>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="border-b border-[#1E2D42] text-[10px] uppercase tracking-wider text-[#64748B]">
                  <tr>
                    <th className="px-4 py-2 font-semibold">Batter</th>
                    <th className="px-3 py-2 font-semibold text-right">R</th>
                    <th className="px-3 py-2 font-semibold text-right">B</th>
                    <th className="px-3 py-2 font-semibold text-right">4s</th>
                    <th className="px-3 py-2 font-semibold text-right">6s</th>
                    <th className="px-4 py-2 font-semibold text-right">SR</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[#1E2D42]">
                  {activeScorecardInnings.batting
                    .filter((b) => !b.out)
                    .slice(0, 2)
                    .map((batter) => (
                      <tr key={batter.batter.id}>
                        <td className="px-4 py-2.5 font-medium text-[#F8FAFC]">
                          {batter.batter.name}
                          <span className="text-[#00C896] ml-1">*</span>
                        </td>
                        <td className="px-3 py-2.5 text-right font-bold text-[#F8FAFC] tabular">{batter.runs}</td>
                        <td className="px-3 py-2.5 text-right text-[#94A3B8] tabular">{batter.ballsFaced}</td>
                        <td className="px-3 py-2.5 text-right text-[#94A3B8] tabular">{batter.fours}</td>
                        <td className="px-3 py-2.5 text-right text-[#94A3B8] tabular">{batter.sixes}</td>
                        <td className="px-4 py-2.5 text-right text-[#94A3B8] tabular">
                          {batter.strikeRate != null ? Number(batter.strikeRate).toFixed(1) : '0.0'}
                        </td>
                      </tr>
                    ))}
                </tbody>
              </table>
            </div>
          </section>
        )}

        {/* Recent Ball Feed */}
        <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md">
          <div className="px-4 py-3 border-b border-[#1E2D42] flex items-center justify-between gap-2">
            <h2 className="text-sm font-semibold text-[#F8FAFC]">Latest Deliveries</h2>
            <button
              type="button"
              onClick={() => onSelectTab('balls')}
              className="text-xs font-medium text-[#00C896] hover:underline inline-flex items-center gap-1"
            >
              <span>All Ball-by-Ball</span>
              <ArrowRight className="h-3 w-3" aria-hidden="true" />
            </button>
          </div>
          {recentSix.length > 0 ? (
            <ul className="divide-y divide-[#1E2D42]">
              {recentSix.map((ball) => {
                const total = getDeliveryTotalRuns(ball)
                const isWicket = ball.dismissedPlayerId != null || Boolean(ball.wicketType)
                return (
                  <li key={ball.seq} className="px-4 py-2.5 flex items-center justify-between gap-3">
                    <div className="flex items-center gap-3 min-w-0">
                      <span className="w-10 text-xs font-semibold text-[#94A3B8] tabular shrink-0">
                        {formatOverBallPosition(ball)}
                      </span>
                      <DeliveryBadge ball={ball} size="sm" />
                      <p className="text-xs text-[#F8FAFC] truncate">
                        {isWicket
                          ? `Wicket! ${formatWicketType(ball.wicketType) || 'Out'}`
                          : ball.wides > 0
                            ? `${ball.wides} wide${ball.wides > 1 ? 's' : ''}`
                            : ball.noBalls > 0
                              ? `No-ball (${total} run${total === 1 ? '' : 's'})`
                              : ball.batRuns === 6
                                ? 'Six runs'
                                : ball.batRuns === 4
                                  ? 'Four runs'
                                  : total === 0
                                    ? 'Dot ball'
                                    : `${total} run${total === 1 ? '' : 's'}`}
                      </p>
                    </div>
                    <span className="text-xs font-semibold text-[#94A3B8] tabular shrink-0">
                      {ball.scoreAfter}/{ball.wicketsAfter}
                    </span>
                  </li>
                )
              })}
            </ul>
          ) : (
            <div className="px-4 py-8 text-center text-xs text-[#94A3B8]">
              Waiting for the next ball from the live stream…
            </div>
          )}
        </section>
      </div>

      {/* Right sidebar */}
      <aside className="lg:col-span-4 space-y-5">
        {/* Prediction Window CTA */}
        <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md p-4">
          <div className="flex items-center justify-between gap-2 mb-2">
            <div className="flex items-center gap-2">
              <Target className="h-4 w-4 text-[#00C896]" aria-hidden="true" />
              <h2 className="text-sm font-semibold text-[#F8FAFC]">Over Predictions</h2>
            </div>
            <Badge tone={board?.next ? 'primary' : 'neutral'}>
              {board?.next ? 'Open' : 'Closed'}
            </Badge>
          </div>
          <p className="text-xs text-[#94A3B8] leading-relaxed">
            {board?.next
              ? `Predict total runs (including extras) in Innings ${board.next.innings}, Over ${board.next.over}. Exact picks score 10 points.`
              : 'Waiting for the next unstarted over in the live innings.'}
          </p>
          <div className="mt-3.5">
            <Button variant="primary" size="sm" className="w-full" onClick={() => onSelectTab('predictions')}>
              {board?.next ? `Predict Over ${board.next.over}` : 'Open Predictions'}
              <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
            </Button>
          </div>
        </section>

        {/* Mini Leaderboard */}
        <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md">
          <div className="px-4 py-3 border-b border-[#1E2D42] flex items-center justify-between">
            <div className="flex items-center gap-2">
              <Trophy className="h-4 w-4 text-[#3B82F6]" aria-hidden="true" />
              <h2 className="text-sm font-semibold text-[#F8FAFC]">Top Fans</h2>
            </div>
            <button
              type="button"
              onClick={() => onSelectTab('leaderboard')}
              className="text-xs font-medium text-[#00C896] hover:underline"
            >
              View All
            </button>
          </div>
          {board?.leaderboard?.length ? (
            <ul className="divide-y divide-[#1E2D42]">
              {board.leaderboard.slice(0, 5).map((row) => (
                <li key={row.userId} className="px-4 py-2.5 flex items-center justify-between text-xs">
                  <div className="flex items-center gap-2.5 min-w-0">
                    <span className="w-5 font-bold text-[#94A3B8] tabular">#{row.rank}</span>
                    <span className="font-medium text-[#F8FAFC] truncate">{row.name}</span>
                  </div>
                  <span className="font-bold text-[#00C896] tabular">{row.points} pts</span>
                </li>
              ))}
            </ul>
          ) : (
            <p className="px-4 py-5 text-xs text-[#94A3B8]">
              Standings populate automatically once the first predicted over completes.
            </p>
          )}
        </section>

        {/* Match Info / Innings Recap */}
        <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md p-4 space-y-2.5 text-xs">
          <h2 className="text-sm font-semibold text-[#F8FAFC] mb-1">Match Details</h2>
          <div className="flex items-center justify-between text-[#94A3B8]">
            <span>Fixture</span>
            <span className="text-[#F8FAFC] font-medium">
              {homeTeam.shortName} vs {awayTeam.shortName}
            </span>
          </div>
          <div className="flex items-center justify-between text-[#94A3B8]">
            <span>Ball Stream</span>
            <span className="inline-flex items-center gap-1 text-[#00C896] font-medium tabular">
              <Radio className="h-3 w-3" aria-hidden="true" />
              {streamStatus === 'live' ? `Connected (seq #${lastSeq})` : streamStatus}
            </span>
          </div>
          {previousInnings && (
            <div className="flex items-center justify-between text-[#94A3B8]">
              <span>1st Innings</span>
              <span className="text-[#F8FAFC] font-medium tabular">
                {previousInnings.runs}/{previousInnings.wickets} ({previousInnings.overs})
              </span>
            </div>
          )}
          <div className="flex items-center justify-between text-[#94A3B8]">
            <span>Scorecard Access</span>
            <span className="inline-flex items-center gap-1 text-[#94A3B8]">
              {isAuthenticated ? (
                <>
                  <ShieldCheck className="h-3 w-3 text-[#00C896]" aria-hidden="true" />
                  <span>Full view</span>
                </>
              ) : (
                <>
                  <Lock className="h-3 w-3" aria-hidden="true" />
                  <span>Sign in for player stats</span>
                </>
              )}
            </span>
          </div>
        </section>
      </aside>
    </div>
  )
}
