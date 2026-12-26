import { useState } from 'react'
import { AlertCircle, Lock, RefreshCw } from 'lucide-react'
import { useAuth } from '../../context/AuthContext'
import { formatWicketType } from '../../utils/cricket'
import { cn } from '../../utils/format'
import { Button } from '../ui/Button'
import { Skeleton } from '../ui/Skeleton'
import { StateNotice } from '../ui/StateNotice'

export function ScorecardTab({ scorecard, isLoading, error, onRefresh }) {
  const { isAuthenticated, openAuthModal } = useAuth()
  const [selectedIndex, setSelectedIndex] = useState(0)

  if (!isAuthenticated) {
    return (
      <StateNotice
        icon={Lock}
        tone="info"
        title="Sign in to view the full player scorecard"
        description="The backend currently protects GET /api/matches/{publicId}/scorecard behind JWT authentication. Public live runs, wickets, overs, and ball-by-ball updates remain available in Overview and Ball-by-Ball."
        action={
          <Button
            variant="primary"
            onClick={() => openAuthModal('login', 'Sign in to load the full batting and bowling scorecard.')}
          >
            Sign in to view scorecard
          </Button>
        }
      />
    )
  }

  if (isLoading && !scorecard) {
    return (
      <div className="space-y-4">
        <Skeleton className="h-10 w-64" />
        <Skeleton className="h-64 w-full" />
        <Skeleton className="h-44 w-full" />
      </div>
    )
  }

  if (error && !scorecard) {
    return (
      <StateNotice
        icon={AlertCircle}
        tone="error"
        title="Could not load scorecard"
        description={error.message || 'The scorecard endpoint returned an error.'}
        action={
          <Button variant="secondary" size="sm" onClick={onRefresh}>
            <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Retry</span>
          </Button>
        }
      />
    )
  }

  const inningsList = scorecard?.innings || []
  if (inningsList.length === 0) {
    return (
      <StateNotice
        title="Scorecard not available yet"
        description="Player statistics appear once the first innings begins."
      />
    )
  }

  const safeIdx = Math.min(selectedIndex, inningsList.length - 1)
  const card = inningsList[safeIdx]

  return (
    <div className="space-y-5">
      {/* Innings selector */}
      <div className="flex items-center justify-between gap-3 flex-wrap">
        <div className="flex items-center gap-2 flex-wrap">
          {inningsList.map((inn, idx) => (
            <button
              key={inn.inningsId}
              type="button"
              onClick={() => setSelectedIndex(idx)}
              className={cn(
                'h-9 px-3.5 rounded-md border text-xs font-semibold transition-colors tabular',
                idx === safeIdx
                  ? 'border-[#00C896] bg-[#00C896]/12 text-[#00C896]'
                  : 'border-[#1E2D42] bg-[#111C2C] text-[#94A3B8] hover:text-[#F8FAFC]'
              )}
            >
              {inn.battingTeam} · {inn.runs}/{inn.wickets} ({inn.overs})
            </button>
          ))}
        </div>

        <Button variant="ghost" size="sm" onClick={onRefresh}>
          <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
          <span>Refresh</span>
        </Button>
      </div>

      {/* Batting Table */}
      <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md overflow-hidden">
        <div className="px-4 py-3 border-b border-[#1E2D42] flex items-center justify-between gap-2">
          <h2 className="text-sm font-semibold text-[#F8FAFC]">{card.battingTeam} Batting</h2>
          <span className="text-xs text-[#94A3B8] tabular">
            Run rate <strong className="text-[#F8FAFC]">{card.runRate != null ? Number(card.runRate).toFixed(2) : '—'}</strong>
          </span>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="border-b border-[#1E2D42] bg-[#0D1726] text-[10px] uppercase tracking-wider text-[#64748B]">
              <tr>
                <th className="px-4 py-2.5 font-semibold">Batter</th>
                <th className="px-3 py-2.5 font-semibold">Status</th>
                <th className="px-3 py-2.5 font-semibold text-right">R</th>
                <th className="px-3 py-2.5 font-semibold text-right">B</th>
                <th className="px-3 py-2.5 font-semibold text-right">4s</th>
                <th className="px-3 py-2.5 font-semibold text-right">6s</th>
                <th className="px-4 py-2.5 font-semibold text-right">SR</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#1E2D42]">
              {card.batting.map((row) => (
                <tr key={row.batter.id} className="hover:bg-[#162336]/50">
                  <td className="px-4 py-2.5 font-medium text-[#F8FAFC] whitespace-nowrap">
                    {row.batter.name}
                    {!row.out && <span className="text-[#00C896] ml-1">*</span>}
                  </td>
                  <td className="px-3 py-2.5 text-[#94A3B8] whitespace-nowrap">
                    {row.out ? formatWicketType(row.dismissal) || 'Out' : 'Not out'}
                  </td>
                  <td className="px-3 py-2.5 text-right font-bold text-[#F8FAFC] tabular">{row.runs}</td>
                  <td className="px-3 py-2.5 text-right text-[#94A3B8] tabular">{row.ballsFaced}</td>
                  <td className="px-3 py-2.5 text-right text-[#94A3B8] tabular">{row.fours}</td>
                  <td className="px-3 py-2.5 text-right text-[#94A3B8] tabular">{row.sixes}</td>
                  <td className="px-4 py-2.5 text-right text-[#94A3B8] tabular">
                    {row.strikeRate != null ? Number(row.strikeRate).toFixed(1) : '0.0'}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <div className="px-4 py-3 border-t border-[#1E2D42] bg-[#0D1726] flex flex-wrap items-center justify-between gap-2 text-xs">
          <span className="text-[#94A3B8]">
            Extras:{' '}
            <strong className="text-[#F8FAFC] tabular">{card.extras?.total ?? 0}</strong>{' '}
            <span className="text-[#64748B] tabular">
              (wd {card.extras?.wides ?? 0}, nb {card.extras?.noBalls ?? 0}, b {card.extras?.byes ?? 0}, lb{' '}
              {card.extras?.legByes ?? 0}, p {card.extras?.penaltyRuns ?? 0})
            </span>
          </span>
          <span className="font-bold text-[#F8FAFC] tabular">
            Total: {card.runs}/{card.wickets} ({card.overs} ov)
          </span>
        </div>
        {card.yetToBat?.length > 0 && (
          <div className="px-4 py-2.5 border-t border-[#1E2D42] text-xs text-[#94A3B8]">
            <span className="font-semibold text-[#F8FAFC] mr-2">Yet to bat:</span>
            {card.yetToBat.map((p) => p.name).join(', ')}
          </div>
        )}
      </section>

      {/* Bowling Table */}
      <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md overflow-hidden">
        <div className="px-4 py-3 border-b border-[#1E2D42]">
          <h2 className="text-sm font-semibold text-[#F8FAFC]">{card.bowlingTeam} Bowling</h2>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="border-b border-[#1E2D42] bg-[#0D1726] text-[10px] uppercase tracking-wider text-[#64748B]">
              <tr>
                <th className="px-4 py-2.5 font-semibold">Bowler</th>
                <th className="px-3 py-2.5 font-semibold text-right">O</th>
                <th className="px-3 py-2.5 font-semibold text-right">M</th>
                <th className="px-3 py-2.5 font-semibold text-right">R</th>
                <th className="px-3 py-2.5 font-semibold text-right">W</th>
                <th className="px-3 py-2.5 font-semibold text-right">WD</th>
                <th className="px-3 py-2.5 font-semibold text-right">NB</th>
                <th className="px-4 py-2.5 font-semibold text-right">Econ</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#1E2D42]">
              {card.bowling.map((row) => (
                <tr key={row.bowler.id} className="hover:bg-[#162336]/50">
                  <td className="px-4 py-2.5 font-medium text-[#F8FAFC] whitespace-nowrap">
                    {row.bowler.name}
                  </td>
                  <td className="px-3 py-2.5 text-right text-[#94A3B8] tabular">{row.overs}</td>
                  <td className="px-3 py-2.5 text-right text-[#94A3B8] tabular">{row.maidens}</td>
                  <td className="px-3 py-2.5 text-right text-[#F8FAFC] tabular">{row.runsConceded}</td>
                  <td className="px-3 py-2.5 text-right font-bold text-[#00C896] tabular">{row.wickets}</td>
                  <td className="px-3 py-2.5 text-right text-[#94A3B8] tabular">{row.wides}</td>
                  <td className="px-3 py-2.5 text-right text-[#94A3B8] tabular">{row.noBalls}</td>
                  <td className="px-4 py-2.5 text-right text-[#94A3B8] tabular">
                    {row.economy != null ? Number(row.economy).toFixed(2) : '—'}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      {/* Fall of Wickets & Over Summaries */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
        <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md p-4">
          <h3 className="text-sm font-semibold text-[#F8FAFC] mb-3">Fall of Wickets</h3>
          {card.fallOfWickets?.length ? (
            <div className="flex flex-wrap gap-2">
              {card.fallOfWickets.map((w) => (
                <span
                  key={w.seq}
                  className="inline-flex items-center gap-1.5 rounded border border-[#1E2D42] bg-[#0D1726] px-2.5 py-1 text-xs tabular"
                >
                  <strong className="text-[#FF6B6B]">
                    {w.score}-{w.number}
                  </strong>
                  <span className="text-[#F8FAFC]">{w.batter.name}</span>
                  <span className="text-[#64748B]">({w.overs})</span>
                </span>
              ))}
            </div>
          ) : (
            <p className="text-xs text-[#64748B]">No wickets fallen in this innings yet.</p>
          )}
        </section>

        <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md p-4">
          <h3 className="text-sm font-semibold text-[#F8FAFC] mb-3">Partnerships</h3>
          {card.partnerships?.length ? (
            <ul className="space-y-2 text-xs">
              {card.partnerships.map((p) => (
                <li
                  key={p.number}
                  className="flex items-center justify-between gap-2 pb-2 border-b border-[#1E2D42] last:border-0 last:pb-0"
                >
                  <span className="text-[#F8FAFC] truncate">
                    {p.first.name} & {p.second.name}
                    {p.unbroken && <span className="text-[#00C896] ml-1">*</span>}
                  </span>
                  <span className="text-[#94A3B8] tabular shrink-0">
                    <strong className="text-[#F8FAFC]">{p.runs}</strong> ({p.legalBalls} balls)
                  </span>
                </li>
              ))}
            </ul>
          ) : (
            <p className="text-xs text-[#64748B]">No partnership data recorded yet.</p>
          )}
        </section>
      </div>
    </div>
  )
}
