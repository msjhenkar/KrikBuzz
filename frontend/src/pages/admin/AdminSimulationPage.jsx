import { useRef, useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { AlertCircle, CheckCircle2, Info, Play, Square, Zap } from 'lucide-react'
import { simulateDemoBall } from '../../api/matches'
import { useBallStream } from '../../hooks/useBallStream'
import { useMatchesQuery, useMatchScoreQuery } from '../../hooks/useMatchData'
import { deriveLiveStateFromBalls, formatOverBallPosition, getDeliveryTotalRuns } from '../../utils/cricket'
import { DeliveryBadge } from '../../components/matches/DeliveryBadge'
import { Badge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { ConnectionStatus } from '../../components/ui/ConnectionStatus'
import { StateNotice } from '../../components/ui/StateNotice'

export function AdminSimulationPage() {
  const queryClient = useQueryClient()
  const matchesQuery = useMatchesQuery({ status: 'all', page: 0, size: 50 })
  const matches = matchesQuery.data?.content || []

  const [selectedMatchId, setSelectedMatchId] = useState('demo')
  const [busy, setBusy] = useState(false)
  const [burstRunning, setBurstRunning] = useState(false)
  const [result, setResult] = useState(null)
  const stopRef = useRef(false)

  const scoreQuery = useMatchScoreQuery(selectedMatchId, { enabled: Boolean(selectedMatchId) })
  const stream = useBallStream(selectedMatchId, { enabled: Boolean(selectedMatchId) })

  const selectedMeta = matches.find((m) => m.publicId === selectedMatchId) || null
  const derived = deriveLiveStateFromBalls(stream.balls, {
    oversPerInnings: selectedMeta?.oversPerInnings || 20,
    matchPublicId: selectedMatchId,
  })
  const authInnings = scoreQuery.data?.innings || []
  const current =
    (authInnings.length > 0 ? authInnings[authInnings.length - 1] : null) ||
    derived.currentInnings
  const recentBalls = [...stream.balls].slice(-12).reverse()

  const advanceOnce = async () => {
    setBusy(true)
    setResult(null)
    try {
      const updated = await simulateDemoBall(selectedMatchId)
      queryClient.invalidateQueries({ queryKey: ['match-score', selectedMatchId] })
      queryClient.invalidateQueries({ queryKey: ['scorecard', selectedMatchId] })
      const inn = updated?.innings?.[updated.innings.length - 1]
      setResult({
        type: 'success',
        text: `Advanced to seq #${updated.lastSeq}${inn ? ` · ${inn.runs}/${inn.wickets} (${inn.overs})` : ''}`,
      })
      return true
    } catch (err) {
      setResult({
        type: 'error',
        text: err?.message || 'Simulation request failed. Only demo matches support /simulate.',
      })
      return false
    } finally {
      setBusy(false)
    }
  }

  const runBurst = async (count = 5) => {
    if (burstRunning || busy) return
    stopRef.current = false
    setBurstRunning(true)
    let completed = 0
    for (let i = 0; i < count; i += 1) {
      if (stopRef.current) break
      const ok = await advanceOnce()
      if (!ok) break
      completed += 1
      if (i < count - 1 && !stopRef.current) {
        await new Promise((r) => setTimeout(r, 350))
      }
    }
    setBurstRunning(false)
    if (completed > 0 && !stopRef.current) {
      setResult({ type: 'success', text: `Triggered ${completed} simulated deliveries.` })
    }
  }

  return (
    <div className="space-y-6">
      <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md overflow-hidden">
        <div className="px-4 py-3 border-b border-[#1E2D42] bg-[#0D1726] flex items-center justify-between gap-2 flex-wrap">
          <div className="flex items-center gap-2">
            <Play className="h-4 w-4 text-[#00C896]" aria-hidden="true" />
            <h2 className="text-sm font-semibold text-[#F8FAFC]">Match Simulation Controls</h2>
          </div>
          <ConnectionStatus
            status={stream.status}
            reconnectAttempt={stream.reconnectAttempt}
            onReconnect={stream.reconnectNow}
          />
        </div>

        <div className="p-5 space-y-5">
          <div className="flex flex-wrap items-end justify-between gap-4">
            <div className="w-full sm:w-64">
              <label htmlFor="sim-match" className="block text-xs font-medium text-[#94A3B8] mb-1">
                Target match
              </label>
              <select
                id="sim-match"
                value={selectedMatchId}
                onChange={(e) => {
                  setSelectedMatchId(e.target.value)
                  setResult(null)
                }}
                className="w-full h-9 rounded-md border border-[#2B3E59] bg-[#080F19] px-3 text-sm text-[#F8FAFC] focus:border-[#00C896] focus:outline-none"
              >
                {matches.length === 0 && <option value="demo">demo</option>}
                {matches.map((m) => (
                  <option key={m.publicId} value={m.publicId}>
                    {m.publicId} ({m.status})
                  </option>
                ))}
              </select>
            </div>

            <div className="flex flex-wrap items-center gap-2">
              <Button
                variant="primary"
                onClick={advanceOnce}
                disabled={busy || burstRunning}
              >
                <Play className="h-4 w-4" aria-hidden="true" />
                <span>{busy ? 'Simulating…' : 'Advance 1 Ball'}</span>
              </Button>
              {burstRunning ? (
                <Button
                  variant="danger"
                  onClick={() => {
                    stopRef.current = true
                  }}
                >
                  <Square className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>Stop</span>
                </Button>
              ) : (
                <Button
                  variant="secondary"
                  onClick={() => runBurst(5)}
                  disabled={busy}
                >
                  <Zap className="h-4 w-4" aria-hidden="true" />
                  <span>Burst 5 Balls</span>
                </Button>
              )}
            </div>
          </div>

          {/* Live stats */}
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 border border-[#1E2D42] bg-[#0B1422] rounded-md p-3.5">
            <div>
              <p className="text-[10px] font-semibold uppercase tracking-wider text-[#64748B]">Score</p>
              <p className="text-xl font-bold text-[#F8FAFC] tabular mt-0.5">
                {current ? `${current.runs}/${current.wickets}` : '—'}
              </p>
            </div>
            <div>
              <p className="text-[10px] font-semibold uppercase tracking-wider text-[#64748B]">Overs</p>
              <p className="text-xl font-bold text-[#F8FAFC] tabular mt-0.5">
                {current ? current.overs : '0.0'}
              </p>
            </div>
            <div>
              <p className="text-[10px] font-semibold uppercase tracking-wider text-[#64748B]">Last Seq</p>
              <p className="text-xl font-bold text-[#00C896] tabular mt-0.5">
                #{Math.max(stream.lastSeq || 0, scoreQuery.data?.lastSeq || 0)}
              </p>
            </div>
            <div>
              <p className="text-[10px] font-semibold uppercase tracking-wider text-[#64748B]">Innings</p>
              <p className="text-xl font-bold text-[#F8FAFC] tabular mt-0.5">
                {current?.inningsNumber ?? '—'}
              </p>
            </div>
          </div>

          {result && (
            <div
              className={`rounded border px-3.5 py-2.5 flex items-center gap-2 text-xs ${
                result.type === 'success'
                  ? 'border-[#00C896]/40 bg-[#00C896]/10 text-[#00C896]'
                  : 'border-[#FF4545]/40 bg-[#FF4545]/10 text-[#FF8A8A]'
              }`}
              role="status"
            >
              {result.type === 'success' ? (
                <CheckCircle2 className="h-4 w-4 shrink-0" aria-hidden="true" />
              ) : (
                <AlertCircle className="h-4 w-4 shrink-0" aria-hidden="true" />
              )}
              <span>{result.text}</span>
            </div>
          )}

          <StateNotice
            compact
            tone="info"
            icon={Info}
            title="Automatic DemoClock schedule"
            description="In the backend, DemoClock runs every 2000ms when krikbuzz.simulator.enabled=true (default). There is no REST endpoint to pause or resume the background scheduler at runtime."
          />
        </div>
      </section>

      {/* Live Output Feed */}
      <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md overflow-hidden">
        <div className="px-4 py-3 border-b border-[#1E2D42] flex items-center justify-between">
          <h3 className="text-sm font-semibold text-[#F8FAFC]">Recent Streamed Deliveries</h3>
          <Badge tone="neutral" className="tabular">
            POST /api/matches/{selectedMatchId}/simulate
          </Badge>
        </div>
        {recentBalls.length === 0 ? (
          <p className="px-4 py-6 text-xs text-[#64748B]">Waiting for deliveries on {selectedMatchId}…</p>
        ) : (
          <ul className="divide-y divide-[#1E2D42]">
            {recentBalls.map((ball) => (
              <li key={ball.seq} className="px-4 py-2.5 flex items-center justify-between gap-3 text-xs">
                <div className="flex items-center gap-3">
                  <span className="w-10 text-[#94A3B8] font-semibold tabular">
                    {formatOverBallPosition(ball)}
                  </span>
                  <DeliveryBadge ball={ball} size="sm" />
                  <span className="text-[#F8FAFC] tabular">
                    Seq #{ball.seq} · {getDeliveryTotalRuns(ball)} run{getDeliveryTotalRuns(ball) === 1 ? '' : 's'}
                    {ball.dismissedPlayerId != null ? ` · Wicket (${ball.wicketType})` : ''}
                  </span>
                </div>
                <span className="font-bold text-[#94A3B8] tabular">
                  {ball.scoreAfter}/{ball.wicketsAfter}
                </span>
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  )
}
