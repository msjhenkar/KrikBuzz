import { useEffect, useMemo, useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import {
  Activity,
  AlertCircle,
  CheckCircle2,
  PlayCircle,
  RefreshCw,
  Send,
} from 'lucide-react'
import { recordDelivery, startInnings } from '../../api/admin'
import { useBallStream } from '../../hooks/useBallStream'
import {
  useMatchesQuery,
  useMatchScoreQuery,
  useScorecardQuery,
} from '../../hooks/useMatchData'
import {
  validateBallDraft,
  validateStartInningsDraft,
  WICKET_TYPES,
} from '../../utils/admin'
import { cn } from '../../utils/format'
import { DeliveryBadge } from '../../components/matches/DeliveryBadge'
import { Badge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { ConnectionStatus } from '../../components/ui/ConnectionStatus'
import { StateNotice } from '../../components/ui/StateNotice'

const QUICK_RUNS = [0, 1, 2, 3, 4, 6]

export function AdminScoringPage() {
  const queryClient = useQueryClient()
  const matchesQuery = useMatchesQuery({ status: 'all', page: 0, size: 50 })
  const matches = matchesQuery.data?.content || []

  const [selectedMatchId, setSelectedMatchId] = useState('demo')
  const scoreQuery = useMatchScoreQuery(selectedMatchId, { enabled: Boolean(selectedMatchId) })
  const scorecardQuery = useScorecardQuery(selectedMatchId, { enabled: Boolean(selectedMatchId) })
  const stream = useBallStream(selectedMatchId, { enabled: Boolean(selectedMatchId) })

  const score = scoreQuery.data || null
  const currentInnings = score?.innings?.length ? score.innings[score.innings.length - 1] : null
  const selectedMeta = matches.find((m) => m.publicId === selectedMatchId) || null
  const activeCard = scorecardQuery.data?.innings?.length
    ? scorecardQuery.data.innings[scorecardQuery.data.innings.length - 1]
    : null

  // Build player ID -> name lookup from scorecard when available
  const playerNames = useMemo(() => {
    const map = new Map()
    for (const card of scorecardQuery.data?.innings || []) {
      for (const b of card.batting || []) map.set(b.batter.id, b.batter.name)
      for (const p of card.yetToBat || []) map.set(p.id, p.name)
      for (const bw of card.bowling || []) map.set(bw.bowler.id, bw.bowler.name)
    }
    return map
  }, [scorecardQuery.data])

  const labelForPlayer = (id) => {
    if (!id) return '—'
    const name = playerNames.get(Number(id))
    return name ? `${name} (#${id})` : `Player #${id}`
  }

  // Known bowlers from scorecard for quick dropdown
  const bowlerOptions = useMemo(() => {
    return (activeCard?.bowling || []).map((row) => row.bowler)
  }, [activeCard])

  // Start innings form state
  const [startForm, setStartForm] = useState({
    battingTeamId: '',
    strikerId: '',
    nonStrikerId: '',
  })
  const [startBusy, setStartBusy] = useState(false)
  const [startFeedback, setStartFeedback] = useState(null)

  useEffect(() => {
    if (selectedMeta?.homeTeamId && !startForm.battingTeamId) {
      setStartForm((prev) => ({ ...prev, battingTeamId: String(selectedMeta.homeTeamId) }))
    }
  }, [selectedMeta?.homeTeamId, startForm.battingTeamId])

  // Ball delivery form state
  const [ballForm, setBallForm] = useState({
    expectedSeq: 0,
    bowlerId: '',
    batRuns: 0,
    wides: 0,
    noBalls: 0,
    byes: 0,
    legByes: 0,
    penaltyRuns: 0,
    isWicket: false,
    dismissedPlayerId: '',
    wicketType: 'BOWLED',
    nextBatterId: '',
  })
  const [ballBusy, setBallBusy] = useState(false)
  const [ballFeedback, setBallFeedback] = useState(null)

  // Keep expectedSeq and locked mid-over bowler synced with live score snapshot
  useEffect(() => {
    if (!score) return
    setBallForm((prev) => ({
      ...prev,
      expectedSeq: score.lastSeq ?? prev.expectedSeq,
      bowlerId:
        currentInnings?.currentBowlerId != null
          ? String(currentInnings.currentBowlerId)
          : prev.bowlerId,
      dismissedPlayerId:
        prev.isWicket && !prev.dismissedPlayerId && currentInnings?.strikerId != null
          ? String(currentInnings.strikerId)
          : prev.dismissedPlayerId,
    }))
  }, [score, currentInnings?.currentBowlerId, currentInnings?.strikerId])

  const refreshMatch = () => {
    queryClient.invalidateQueries({ queryKey: ['match-score', selectedMatchId] })
    queryClient.invalidateQueries({ queryKey: ['scorecard', selectedMatchId] })
  }

  const handleStartInnings = async (e) => {
    e.preventDefault()
    setStartFeedback(null)
    const check = validateStartInningsDraft(startForm)
    if (!check.valid) {
      setStartFeedback({ type: 'error', text: Object.values(check.errors)[0] })
      return
    }
    setStartBusy(true)
    try {
      const updated = await startInnings(selectedMatchId, startForm)
      queryClient.setQueryData(['match-score', selectedMatchId], updated)
      refreshMatch()
      setStartFeedback({ type: 'success', text: 'Innings started successfully.' })
    } catch (err) {
      setStartFeedback({ type: 'error', text: err?.message || 'Could not start innings.' })
    } finally {
      setStartBusy(false)
    }
  }

  const handleRecordBall = async (e) => {
    e.preventDefault()
    if (!currentInnings?.inningsId) return
    setBallFeedback(null)

    const check = validateBallDraft(ballForm)
    if (!check.valid) {
      setBallFeedback({ type: 'error', text: Object.values(check.errors)[0] })
      return
    }

    setBallBusy(true)
    try {
      const updated = await recordDelivery(selectedMatchId, currentInnings.inningsId, {
        ...ballForm,
        dismissedPlayerId: ballForm.isWicket ? ballForm.dismissedPlayerId : null,
        wicketType: ballForm.isWicket ? ballForm.wicketType : null,
        nextBatterId: ballForm.isWicket ? ballForm.nextBatterId : null,
      })
      queryClient.setQueryData(['match-score', selectedMatchId], updated)
      refreshMatch()
      setBallForm((prev) => ({
        ...prev,
        expectedSeq: updated.lastSeq,
        batRuns: 0,
        wides: 0,
        noBalls: 0,
        byes: 0,
        legByes: 0,
        penaltyRuns: 0,
        isWicket: false,
        dismissedPlayerId: '',
        nextBatterId: '',
      }))
      setBallFeedback({ type: 'success', text: `Delivery recorded (now seq #${updated.lastSeq}).` })
    } catch (err) {
      if (err?.status === 409) {
        refreshMatch()
      }
      setBallFeedback({
        type: 'error',
        text:
          err?.status === 409
            ? `${err.message || 'Score changed on server.'} Synced latest sequence — try again.`
            : err?.message || 'Failed to record delivery.',
      })
    } finally {
      setBallBusy(false)
    }
  }

  const canDeliver = Boolean(currentInnings?.status === 'live' && currentInnings?.strikerId)
  const widesActive = Number(ballForm.wides) > 0
  const batActive = Number(ballForm.batRuns) > 0
  const byesActive = Number(ballForm.byes) > 0
  const legByesActive = Number(ballForm.legByes) > 0

  return (
    <div className="space-y-6">
      {/* Match Picker & Live Header */}
      <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md p-4 space-y-4">
        <div className="flex flex-wrap items-end justify-between gap-4">
          <div className="w-full sm:w-72">
            <label htmlFor="scorer-match" className="block text-xs font-medium text-[#94A3B8] mb-1">
              Select match to score
            </label>
            <select
              id="scorer-match"
              value={selectedMatchId}
              onChange={(e) => {
                setSelectedMatchId(e.target.value)
                setBallFeedback(null)
                setStartFeedback(null)
                setStartForm({ battingTeamId: '', strikerId: '', nonStrikerId: '' })
              }}
              className="w-full h-9 rounded-md border border-[#2B3E59] bg-[#080F19] px-3 text-sm text-[#F8FAFC] focus:border-[#00C896] focus:outline-none"
            >
              {matches.length === 0 && <option value="demo">demo</option>}
              {matches.map((m) => (
                <option key={m.publicId} value={m.publicId}>
                  {m.publicId} · {m.status} ({m.format || 'Match'})
                </option>
              ))}
            </select>
          </div>

          <div className="flex items-center gap-2.5">
            <ConnectionStatus
              status={stream.status}
              reconnectAttempt={stream.reconnectAttempt}
              onReconnect={stream.reconnectNow}
            />
            <Button variant="secondary" size="sm" onClick={refreshMatch}>
              <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Sync Score</span>
            </Button>
          </div>
        </div>

        <div className="grid grid-cols-2 sm:grid-cols-5 gap-3 border border-[#1E2D42] bg-[#0B1422] rounded-md p-3 text-xs">
          <div>
            <p className="text-[10px] uppercase tracking-wider text-[#64748B] font-semibold">Score</p>
            <p className="text-lg font-extrabold text-[#F8FAFC] tabular mt-0.5">
              {currentInnings ? `${currentInnings.runs}/${currentInnings.wickets}` : '—'}
            </p>
          </div>
          <div>
            <p className="text-[10px] uppercase tracking-wider text-[#64748B] font-semibold">Overs</p>
            <p className="text-lg font-bold text-[#F8FAFC] tabular mt-0.5">
              {currentInnings ? currentInnings.overs : '0.0'}
            </p>
          </div>
          <div>
            <p className="text-[10px] uppercase tracking-wider text-[#64748B] font-semibold">Seq Lock</p>
            <p className="text-lg font-bold text-[#00C896] tabular mt-0.5">
              #{score?.lastSeq ?? stream.lastSeq ?? 0}
            </p>
          </div>
          <div>
            <p className="text-[10px] uppercase tracking-wider text-[#64748B] font-semibold">Striker</p>
            <p className="font-medium text-[#F8FAFC] truncate mt-1">
              {labelForPlayer(currentInnings?.strikerId)}
            </p>
          </div>
          <div>
            <p className="text-[10px] uppercase tracking-wider text-[#64748B] font-semibold">Non-Striker</p>
            <p className="font-medium text-[#F8FAFC] truncate mt-1">
              {labelForPlayer(currentInnings?.nonStrikerId)}
            </p>
          </div>
        </div>

        {selectedMatchId === 'demo' && (
          <StateNotice
            compact
            tone="warning"
            icon={AlertCircle}
            title="Demo auto-simulator is active"
            description="Because DemoClock ticks every 2 seconds on the demo match, manual submissions may occasionally hit HTTP 409 if the scheduler commits first. Click Sync Score and retry."
          />
        )}
      </section>

      {/* Manual Ball-by-Ball Scorer */}
      <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md overflow-hidden">
        <div className="px-4 py-3 border-b border-[#1E2D42] bg-[#0D1726] flex items-center justify-between gap-2 flex-wrap">
          <div className="flex items-center gap-2">
            <Activity className="h-4 w-4 text-[#00C896]" aria-hidden="true" />
            <h2 className="text-sm font-semibold text-[#F8FAFC]">Record Delivery</h2>
          </div>
          {currentInnings?.freeHit && <Badge tone="warning">Free Hit Active</Badge>}
        </div>

        {!canDeliver ? (
          <div className="p-5">
            <StateNotice
              title="No active batting innings ready for scoring"
              description="Use the Start Innings form below to open the innings before submitting deliveries."
            />
          </div>
        ) : (
          <form onSubmit={handleRecordBall} className="p-5 space-y-5">
            {/* Expected seq + Bowler */}
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
              <div>
                <label htmlFor="ball-seq" className="block text-xs font-medium text-[#94A3B8] mb-1">
                  Expected seq
                </label>
                <input
                  id="ball-seq"
                  type="number"
                  min={0}
                  value={ballForm.expectedSeq}
                  onChange={(e) => setBallForm((p) => ({ ...p, expectedSeq: e.target.value }))}
                  className="w-full h-9 rounded-md border border-[#2B3E59] bg-[#080F19] px-3 text-sm text-[#F8FAFC] tabular focus:border-[#00C896] focus:outline-none"
                />
              </div>

              <div className="sm:col-span-2">
                <label htmlFor="ball-bowler" className="block text-xs font-medium text-[#94A3B8] mb-1">
                  Bowler ID{' '}
                  {currentInnings?.currentBowlerId != null ? (
                    <span className="text-[#00C896]">(locked mid-over)</span>
                  ) : (
                    <span className="text-amber-300">(new over — choose bowler)</span>
                  )}
                </label>
                <div className="flex gap-2">
                  <input
                    id="ball-bowler"
                    type="number"
                    min={1}
                    value={ballForm.bowlerId}
                    onChange={(e) => setBallForm((p) => ({ ...p, bowlerId: e.target.value }))}
                    placeholder="Enter bowler player ID"
                    className="flex-1 h-9 rounded-md border border-[#2B3E59] bg-[#080F19] px-3 text-sm text-[#F8FAFC] tabular focus:border-[#00C896] focus:outline-none"
                  />
                  {bowlerOptions.length > 0 && (
                    <select
                      aria-label="Choose from known bowlers"
                      value={ballForm.bowlerId}
                      onChange={(e) => setBallForm((p) => ({ ...p, bowlerId: e.target.value }))}
                      className="w-44 h-9 rounded-md border border-[#2B3E59] bg-[#080F19] px-2 text-xs text-[#F8FAFC] focus:border-[#00C896] focus:outline-none"
                    >
                      <option value="">Known bowlers…</option>
                      {bowlerOptions.map((bw) => (
                        <option key={bw.id} value={bw.id}>
                          {bw.name} (#{bw.id})
                        </option>
                      ))}
                    </select>
                  )}
                </div>
              </div>
            </div>

            {/* Quick Bat Runs */}
            <div>
              <p className="text-xs font-medium text-[#94A3B8] mb-2">Bat runs</p>
              <div className="grid grid-cols-6 gap-2">
                {QUICK_RUNS.map((r) => (
                  <button
                    key={r}
                    type="button"
                    disabled={widesActive || byesActive || legByesActive}
                    onClick={() => setBallForm((p) => ({ ...p, batRuns: r }))}
                    className={cn(
                      'h-10 rounded-md border text-sm font-bold tabular transition-colors disabled:opacity-35 disabled:cursor-not-allowed',
                      Number(ballForm.batRuns) === r && !widesActive && !byesActive && !legByesActive
                        ? r === 6
                          ? 'border-[#00C896] bg-[#00C896] text-[#052018]'
                          : r === 4
                            ? 'border-[#3B82F6] bg-[#3B82F6] text-white'
                            : 'border-[#00C896] bg-[#00C896]/15 text-[#00C896]'
                        : 'border-[#2B3E59] bg-[#0B1422] text-[#F8FAFC] hover:bg-[#162336]'
                    )}
                  >
                    {r}
                  </button>
                ))}
              </div>
            </div>

            {/* Extras */}
            <div className="grid grid-cols-2 sm:grid-cols-5 gap-3">
              <div>
                <label htmlFor="ex-wides" className="block text-[11px] text-[#94A3B8] mb-1">
                  Wides
                </label>
                <input
                  id="ex-wides"
                  type="number"
                  min={0}
                  max={99}
                  value={ballForm.wides}
                  onChange={(e) => {
                    const v = Number(e.target.value) || 0
                    setBallForm((p) => ({
                      ...p,
                      wides: v,
                      ...(v > 0 ? { noBalls: 0, batRuns: 0, byes: 0, legByes: 0 } : {}),
                    }))
                  }}
                  className="w-full h-9 rounded-md border border-[#2B3E59] bg-[#080F19] px-2.5 text-sm text-[#F8FAFC] tabular focus:border-[#00C896] focus:outline-none"
                />
              </div>

              <div>
                <label htmlFor="ex-noball" className="block text-[11px] text-[#94A3B8] mb-1">
                  No Ball (0/1)
                </label>
                <select
                  id="ex-noball"
                  disabled={widesActive}
                  value={ballForm.noBalls}
                  onChange={(e) => setBallForm((p) => ({ ...p, noBalls: Number(e.target.value) }))}
                  className="w-full h-9 rounded-md border border-[#2B3E59] bg-[#080F19] px-2.5 text-sm text-[#F8FAFC] disabled:opacity-40 focus:border-[#00C896] focus:outline-none"
                >
                  <option value={0}>0</option>
                  <option value={1}>1</option>
                </select>
              </div>

              <div>
                <label htmlFor="ex-byes" className="block text-[11px] text-[#94A3B8] mb-1">
                  Byes
                </label>
                <input
                  id="ex-byes"
                  type="number"
                  min={0}
                  max={99}
                  disabled={widesActive || batActive || legByesActive}
                  value={ballForm.byes}
                  onChange={(e) => setBallForm((p) => ({ ...p, byes: Number(e.target.value) || 0 }))}
                  className="w-full h-9 rounded-md border border-[#2B3E59] bg-[#080F19] px-2.5 text-sm text-[#F8FAFC] tabular disabled:opacity-40 focus:border-[#00C896] focus:outline-none"
                />
              </div>

              <div>
                <label htmlFor="ex-legbyes" className="block text-[11px] text-[#94A3B8] mb-1">
                  Leg Byes
                </label>
                <input
                  id="ex-legbyes"
                  type="number"
                  min={0}
                  max={99}
                  disabled={widesActive || batActive || byesActive}
                  value={ballForm.legByes}
                  onChange={(e) => setBallForm((p) => ({ ...p, legByes: Number(e.target.value) || 0 }))}
                  className="w-full h-9 rounded-md border border-[#2B3E59] bg-[#080F19] px-2.5 text-sm text-[#F8FAFC] tabular disabled:opacity-40 focus:border-[#00C896] focus:outline-none"
                />
              </div>

              <div>
                <label htmlFor="ex-penalty" className="block text-[11px] text-[#94A3B8] mb-1">
                  Penalty Runs
                </label>
                <input
                  id="ex-penalty"
                  type="number"
                  min={0}
                  max={99}
                  value={ballForm.penaltyRuns}
                  onChange={(e) => setBallForm((p) => ({ ...p, penaltyRuns: Number(e.target.value) || 0 }))}
                  className="w-full h-9 rounded-md border border-[#2B3E59] bg-[#080F19] px-2.5 text-sm text-[#F8FAFC] tabular focus:border-[#00C896] focus:outline-none"
                />
              </div>
            </div>

            {/* Wicket toggle */}
            <div className="border border-[#1E2D42] bg-[#0B1422] rounded-md p-4 space-y-3">
              <label className="inline-flex items-center gap-2 text-sm font-medium text-[#F8FAFC] cursor-pointer">
                <input
                  type="checkbox"
                  checked={ballForm.isWicket}
                  onChange={(e) => {
                    const checked = e.target.checked
                    setBallForm((p) => ({
                      ...p,
                      isWicket: checked,
                      dismissedPlayerId:
                        checked && currentInnings?.strikerId != null
                          ? String(currentInnings.strikerId)
                          : '',
                    }))
                  }}
                  className="h-4 w-4 accent-[#FF4545]"
                />
                <span>Wicket on this delivery</span>
              </label>

              {ballForm.isWicket && (
                <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 pt-1">
                  <div>
                    <label htmlFor="wkt-type" className="block text-[11px] text-[#94A3B8] mb-1">
                      Dismissal type
                    </label>
                    <select
                      id="wkt-type"
                      value={ballForm.wicketType}
                      onChange={(e) => setBallForm((p) => ({ ...p, wicketType: e.target.value }))}
                      className="w-full h-9 rounded-md border border-[#2B3E59] bg-[#080F19] px-2.5 text-xs text-[#F8FAFC] focus:border-[#00C896] focus:outline-none"
                    >
                      {WICKET_TYPES.map((t) => (
                        <option key={t} value={t}>
                          {t}
                        </option>
                      ))}
                    </select>
                  </div>

                  <div>
                    <label htmlFor="wkt-out" className="block text-[11px] text-[#94A3B8] mb-1">
                      Dismissed batter ID
                    </label>
                    <select
                      id="wkt-out"
                      value={ballForm.dismissedPlayerId}
                      onChange={(e) => setBallForm((p) => ({ ...p, dismissedPlayerId: e.target.value }))}
                      className="w-full h-9 rounded-md border border-[#2B3E59] bg-[#080F19] px-2.5 text-xs text-[#F8FAFC] focus:border-[#00C896] focus:outline-none"
                    >
                      <option value="">Choose batter…</option>
                      {currentInnings?.strikerId && (
                        <option value={currentInnings.strikerId}>
                          Striker: {labelForPlayer(currentInnings.strikerId)}
                        </option>
                      )}
                      {currentInnings?.nonStrikerId && (
                        <option value={currentInnings.nonStrikerId}>
                          Non-striker: {labelForPlayer(currentInnings.nonStrikerId)}
                        </option>
                      )}
                    </select>
                  </div>

                  <div>
                    <label htmlFor="wkt-next" className="block text-[11px] text-[#94A3B8] mb-1">
                      Next batter ID (blank if innings ends)
                    </label>
                    <input
                      id="wkt-next"
                      type="number"
                      min={1}
                      value={ballForm.nextBatterId}
                      onChange={(e) => setBallForm((p) => ({ ...p, nextBatterId: e.target.value }))}
                      list="yet-to-bat-list"
                      placeholder="Replacement ID"
                      className="w-full h-9 rounded-md border border-[#2B3E59] bg-[#080F19] px-2.5 text-sm text-[#F8FAFC] tabular focus:border-[#00C896] focus:outline-none"
                    />
                    {activeCard?.yetToBat?.length > 0 && (
                      <datalist id="yet-to-bat-list">
                        {activeCard.yetToBat.map((p) => (
                          <option key={p.id} value={p.id}>
                            {p.name}
                          </option>
                        ))}
                      </datalist>
                    )}
                  </div>
                </div>
              )}
            </div>

            {ballFeedback && (
              <div
                className={cn(
                  'rounded border px-3.5 py-2.5 flex items-center gap-2 text-xs',
                  ballFeedback.type === 'success'
                    ? 'border-[#00C896]/40 bg-[#00C896]/10 text-[#00C896]'
                    : 'border-[#FF4545]/40 bg-[#FF4545]/10 text-[#FF8A8A]'
                )}
                role="status"
              >
                {ballFeedback.type === 'success' ? (
                  <CheckCircle2 className="h-4 w-4 shrink-0" aria-hidden="true" />
                ) : (
                  <AlertCircle className="h-4 w-4 shrink-0" aria-hidden="true" />
                )}
                <span>{ballFeedback.text}</span>
              </div>
            )}

            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex items-center gap-1.5 flex-wrap">
                {stream.balls.slice(-6).map((b) => (
                  <DeliveryBadge key={b.seq} ball={b} size="sm" />
                ))}
              </div>
              <Button type="submit" variant="primary" size="lg" disabled={ballBusy}>
                <Send className="h-4 w-4" aria-hidden="true" />
                <span>{ballBusy ? 'Submitting…' : 'Record Delivery'}</span>
              </Button>
            </div>
          </form>
        )}
      </section>

      {/* Start Innings Form */}
      <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md overflow-hidden">
        <div className="px-4 py-3 border-b border-[#1E2D42] flex items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <PlayCircle className="h-4 w-4 text-[#3B82F6]" aria-hidden="true" />
            <h2 className="text-sm font-semibold text-[#F8FAFC]">Start Innings</h2>
          </div>
          <span className="text-[11px] font-mono text-[#64748B]">
            POST /api/admin/matches/{selectedMatchId}/innings
          </span>
        </div>

        <form onSubmit={handleStartInnings} className="p-5 space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div>
              <label htmlFor="start-team" className="block text-xs font-medium text-[#94A3B8] mb-1">
                Batting team ID
              </label>
              <input
                id="start-team"
                type="number"
                min={1}
                value={startForm.battingTeamId}
                onChange={(e) => setStartForm((p) => ({ ...p, battingTeamId: e.target.value }))}
                placeholder={selectedMeta ? `e.g. ${selectedMeta.homeTeamId} or ${selectedMeta.awayTeamId}` : 'Team ID'}
                className="w-full h-9 rounded-md border border-[#2B3E59] bg-[#080F19] px-3 text-sm text-[#F8FAFC] tabular focus:border-[#00C896] focus:outline-none"
              />
            </div>

            <div>
              <label htmlFor="start-striker" className="block text-xs font-medium text-[#94A3B8] mb-1">
                Opening striker ID
              </label>
              <input
                id="start-striker"
                type="number"
                min={1}
                value={startForm.strikerId}
                onChange={(e) => setStartForm((p) => ({ ...p, strikerId: e.target.value }))}
                placeholder="Player ID"
                className="w-full h-9 rounded-md border border-[#2B3E59] bg-[#080F19] px-3 text-sm text-[#F8FAFC] tabular focus:border-[#00C896] focus:outline-none"
              />
            </div>

            <div>
              <label htmlFor="start-nonstriker" className="block text-xs font-medium text-[#94A3B8] mb-1">
                Opening non-striker ID
              </label>
              <input
                id="start-nonstriker"
                type="number"
                min={1}
                value={startForm.nonStrikerId}
                onChange={(e) => setStartForm((p) => ({ ...p, nonStrikerId: e.target.value }))}
                placeholder="Player ID"
                className="w-full h-9 rounded-md border border-[#2B3E59] bg-[#080F19] px-3 text-sm text-[#F8FAFC] tabular focus:border-[#00C896] focus:outline-none"
              />
            </div>
          </div>

          {startFeedback && (
            <p className={cn('text-xs', startFeedback.type === 'success' ? 'text-[#00C896]' : 'text-[#FF6B6B]')}>
              {startFeedback.text}
            </p>
          )}

          <div className="flex justify-end">
            <Button type="submit" variant="secondary" disabled={startBusy}>
              {startBusy ? 'Starting…' : 'Start Innings'}
            </Button>
          </div>
        </form>
      </section>
    </div>
  )
}
