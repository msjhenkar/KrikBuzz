import { useEffect, useState } from 'react'
import { AlertCircle, CheckCircle2, Lock, ShieldAlert, Target } from 'lucide-react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { fetchMyPrediction, submitPrediction } from '../../api/predictions'
import { useAuth } from '../../context/AuthContext'
import {
  PREDICTION_BUCKETS,
  classifyPredictionError,
  evaluatePredictionEligibility,
} from '../../utils/predictions'
import { cn } from '../../utils/format'
import { Badge } from '../ui/Badge'
import { Button } from '../ui/Button'
import { ConnectionStatus } from '../ui/ConnectionStatus'
import { StateNotice } from '../ui/StateNotice'

const MATRIX = [
  { pick: '0–5', actual0_5: 10, actual6_10: 3, actual11: 0 },
  { pick: '6–10', actual0_5: 3, actual6_10: 10, actual11: 3 },
  { pick: '11+', actual0_5: 0, actual6_10: 3, actual11: 10 },
]

export function PredictionsTab({ publicId, board, streamStatus, reconnectAttempt, onReconnect }) {
  const { user, isAuthenticated, openAuthModal } = useAuth()
  const [submitting, setSubmitting] = useState(false)
  const queryClient = useQueryClient()
  const pickKey = ['myPrediction', publicId, user?.id, board?.runId, board?.next?.innings, board?.next?.over]
  const checkPick = isAuthenticated && user?.role === 'FAN' && Boolean(board?.next)
  const savedPick = useQuery({
    queryKey: pickKey,
    queryFn: () => fetchMyPrediction(publicId, board),
    enabled: checkPick,
    retry: 1,
    staleTime: 0,
  })
  const submittedPick = savedPick.data
  const [recentPicks, setRecentPicks] = useState([])
  const [feedback, setFeedback] = useState(null)

  // Clear stale feedback when the prediction window moves to a new over
  const targetKey = board?.next ? `${board.runId}-${board.next.innings}-${board.next.over}` : 'closed'
  useEffect(() => {
    setFeedback((prev) => (prev?.type === 'success' && prev?.targetKey === targetKey ? prev : null))
  }, [targetKey])

  // Clear user-specific pick cache on logout or account switch
  useEffect(() => {
    setRecentPicks([])
    setFeedback(null)
  }, [user?.id])

  const eligibility = evaluatePredictionEligibility({
    board,
    user,
    pick: submittedPick,
    isConnected: streamStatus === 'live',
    isSubmitting: submitting,
    checkingPick: checkPick && savedPick.isFetching,
    pickError: checkPick && savedPick.isError,
  })

  const handleSelectBucket = async (bucketId) => {
    if (!isAuthenticated) {
      openAuthModal('login', 'Sign in with a fan account to lock in your over prediction.')
      return
    }
    if (!eligibility.canSubmit || !board?.next) return

    setSubmitting(true)
    setFeedback(null)
    try {
      const receipt = await submitPrediction(publicId, {
        innings: board.next.innings,
        over: board.next.over,
        bucket: bucketId,
        runId: board.runId,
      })
      queryClient.setQueryData(pickKey, receipt)
      setRecentPicks((prev) => [receipt, ...prev].slice(0, 8))
      setFeedback({
        type: 'success',
        targetKey,
        title: 'Prediction locked in',
        message: `You picked ${receipt.bucket} runs for Innings ${receipt.innings}, Over ${receipt.over}.`,
      })
    } catch (err) {
      const classified = classifyPredictionError(err)
      if (classified.kind === 'duplicate') {
        await queryClient.invalidateQueries({ queryKey: pickKey, exact: true })
      }
      if (classified.kind === 'expired_session') {
        openAuthModal('login', classified.message)
      }
      setFeedback({
        type: 'error',
        targetKey,
        title: classified.title,
        message: classified.message,
      })
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
      {/* Main Prediction Panel */}
      <div className="lg:col-span-7 space-y-5">
        <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md overflow-hidden">
          <div className="px-4 py-3 border-b border-[#1E2D42] bg-[#0D1726] flex items-center justify-between gap-2 flex-wrap">
            <div className="flex items-center gap-2">
              <Target className="h-4 w-4 text-[#00C896]" aria-hidden="true" />
              <h2 className="text-sm font-semibold text-[#F8FAFC]">Next Over Prediction</h2>
            </div>
            <ConnectionStatus
              status={streamStatus}
              reconnectAttempt={reconnectAttempt}
              onReconnect={onReconnect}
            />
          </div>

          <div className="p-5 space-y-5">
            <div className="flex items-start justify-between gap-3 flex-wrap">
              <div>
                <p className="text-lg font-bold text-[#F8FAFC] tabular">
                  {board?.next
                    ? `Innings ${board.next.innings} · Over ${board.next.over}`
                    : board
                      ? 'Prediction window closed'
                      : 'Loading prediction window…'}
                </p>
                <p className="text-xs text-[#94A3B8] mt-1">
                  {board?.next
                    ? 'How many total runs (including wides, no-balls, byes, and leg byes) will be scored?'
                    : 'Waiting for the next unstarted over or a new demo loop.'}
                </p>
              </div>
              <Badge tone={eligibility.isLocked ? 'primary' : board?.next ? 'secondary' : 'neutral'}>
                {eligibility.isLocked ? 'Locked' : board?.next ? `Run #${board.runId}` : 'Waiting'}
              </Badge>
            </div>

            {/* Bucket Buttons */}
            <div className="grid grid-cols-3 gap-3" role="group" aria-label="Run range options">
              {PREDICTION_BUCKETS.map((bucket) => {
                const chosen = eligibility.isLocked && submittedPick?.bucket === bucket.id
                const interactive = (!isAuthenticated && Boolean(board?.next) && streamStatus === 'live') || eligibility.canSubmit
                return (
                  <button
                    key={bucket.id}
                    type="button"
                    disabled={!interactive}
                    onClick={() => handleSelectBucket(bucket.id)}
                    className={cn(
                      'rounded-md border px-3 py-4 text-left transition-colors focus-visible:outline-2 focus-visible:outline-[#00C896]',
                      chosen
                        ? 'border-[#00C896] bg-[#00C896]/15 text-[#F8FAFC]'
                        : interactive
                          ? 'border-[#2B3E59] bg-[#0B1422] hover:border-[#00C896] hover:bg-[#162336] text-[#F8FAFC]'
                          : 'border-[#1E2D42] bg-[#0B1422] text-[#64748B] opacity-60 cursor-not-allowed'
                    )}
                  >
                    <span className="block text-xl sm:text-2xl font-extrabold tabular">
                      {bucket.label}
                    </span>
                    <span className="block text-[11px] text-[#94A3B8] mt-1">
                      {chosen ? 'Your locked pick' : bucket.subtitle}
                    </span>
                  </button>
                )
              })}
            </div>

            {/* Inline status & feedback */}
            {feedback && (
              <div
                className={cn(
                  'rounded border px-3.5 py-2.5 flex items-start gap-2.5 text-xs',
                  feedback.type === 'success'
                    ? 'border-[#00C896]/40 bg-[#00C896]/10 text-[#00C896]'
                    : 'border-[#FF4545]/40 bg-[#FF4545]/10 text-[#FF8A8A]'
                )}
                role="status"
              >
                {feedback.type === 'success' ? (
                  <CheckCircle2 className="h-4 w-4 shrink-0 mt-0.5" aria-hidden="true" />
                ) : (
                  <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" aria-hidden="true" />
                )}
                <div>
                  <p className="font-semibold">{feedback.title}</p>
                  <p className="text-[#F8FAFC]/85 mt-0.5">{feedback.message}</p>
                </div>
              </div>
            )}

            {eligibility.isGuest && board?.next && (
              <StateNotice
                compact
                tone="info"
                icon={Lock}
                title="Sign in to submit picks"
                description="Guests can watch live standings. Log in or sign up as a fan to predict."
                action={
                  <Button
                    variant="primary"
                    size="sm"
                    onClick={() => openAuthModal('login', 'Sign in with a fan account to submit over predictions.')}
                  >
                    Sign in
                  </Button>
                }
              />
            )}

            {eligibility.isNonFan && (
              <StateNotice
                compact
                tone="warning"
                icon={ShieldAlert}
                title="FAN role required"
                description="You are signed in with an ADMIN account. The backend restricts POST /api/matches/{id}/predictions to FAN accounts."
              />
            )}

            <p className="text-xs text-[#64748B]">{eligibility.reason}</p>
            {eligibility.state === 'lookup_failed' && (
              <button type="button" onClick={() => savedPick.refetch()}>Retry prediction lookup</button>
            )}
          </div>
        </section>

        {/* Session picks list */}
        <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md">
          <div className="px-4 py-3 border-b border-[#1E2D42]">
            <h3 className="text-sm font-semibold text-[#F8FAFC]">Your Picks This Session</h3>
          </div>
          {recentPicks.length > 0 ? (
            <ul className="divide-y divide-[#1E2D42]">
              {recentPicks.map((p, idx) => (
                <li
                  key={p.id ?? `${p.runId}-${p.innings}-${p.over}-${idx}`}
                  className="px-4 py-2.5 flex items-center justify-between text-xs"
                >
                  <span className="text-[#F8FAFC] tabular font-medium">
                    Run #{p.runId} · Innings {p.innings}, Over {p.over}
                  </span>
                  <Badge tone="primary" className="tabular">
                    {p.bucket} runs
                  </Badge>
                </li>
              ))}
            </ul>
          ) : (
            <p className="px-4 py-5 text-xs text-[#64748B]">
              Submitted picks are shown here for this tab session. Note: the backend does not expose a personal prediction history GET endpoint.
            </p>
          )}
        </section>
      </div>

      {/* Scoring Rules Sidebar */}
      <aside className="lg:col-span-5 space-y-5">
        <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md overflow-hidden">
          <div className="px-4 py-3 border-b border-[#1E2D42]">
            <h3 className="text-sm font-semibold text-[#F8FAFC]">Scoring Matrix</h3>
            <p className="text-[11px] text-[#94A3B8] mt-0.5">
              Exact match earns 10 points. Adjacent range earns 3 points.
            </p>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-xs text-center tabular">
              <thead className="border-b border-[#1E2D42] bg-[#0D1726] text-[10px] uppercase tracking-wider text-[#64748B]">
                <tr>
                  <th className="px-4 py-2.5 text-left font-semibold">Pick \ Actual</th>
                  <th className="px-3 py-2.5 font-semibold">0–5</th>
                  <th className="px-3 py-2.5 font-semibold">6–10</th>
                  <th className="px-3 py-2.5 font-semibold">11+</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#1E2D42]">
                {MATRIX.map((row) => (
                  <tr key={row.pick}>
                    <td className="px-4 py-2.5 text-left font-semibold text-[#F8FAFC]">{row.pick}</td>
                    {[row.actual0_5, row.actual6_10, row.actual11].map((pts, i) => (
                      <td
                        key={i}
                        className={cn(
                          'px-3 py-2.5 font-bold',
                          pts === 10
                            ? 'text-[#00C896] bg-[#00C896]/8'
                            : pts === 3
                              ? 'text-[#60A5FA]'
                              : 'text-[#64748B]'
                        )}
                      >
                        {pts}
                      </td>
                    ))}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>

        <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md p-4 space-y-2 text-xs text-[#94A3B8]">
          <h3 className="text-sm font-semibold text-[#F8FAFC]">Rules</h3>
          <p>• Picks open only for the next unstarted over in the live innings.</p>
          <p>• A wide or no-ball immediately locks that over even when legal balls = 0.</p>
          <p>• Over totals include bat runs plus all extras (wides, no-balls, byes, leg byes, penalties).</p>
          <p>• Ties on the leaderboard break by exact picks, then user ID.</p>
          <p>• Demo match restarts start a fresh leaderboard run automatically.</p>
        </section>
      </aside>
    </div>
  )
}
