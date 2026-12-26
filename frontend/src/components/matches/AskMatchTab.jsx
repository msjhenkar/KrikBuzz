import { AlertTriangle, Sparkles } from 'lucide-react'
import {
  calculateRequiredRunRate,
  calculateRunRate,
  formatRate,
  getMatchSituationText,
} from '../../utils/cricket'
import { Badge } from '../ui/Badge'

const EXAMPLE_QUESTIONS = [
  'What is the current match situation?',
  'What is the required run rate?',
  'How did the last over go?',
  'How many wickets are left?',
]

export function AskMatchTab({
  publicId,
  homeTeam,
  awayTeam,
  currentInnings,
  previousInnings,
  lastSeq,
  matchMeta,
}) {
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

  const situation = getMatchSituationText({
    currentInnings,
    previousInnings,
    battingName: currentInnings?.inningsNumber === 2 ? awayTeam.name : homeTeam.name,
    bowlingName: currentInnings?.inningsNumber === 2 ? homeTeam.name : awayTeam.name,
    status: matchMeta?.status || 'live',
  })

  return (
    <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
      <section className="lg:col-span-8 border border-[#1E2D42] bg-[#111C2C] rounded-md p-5 space-y-5">
        <div className="flex items-start justify-between gap-3 flex-wrap">
          <div className="flex items-center gap-2.5">
            <Sparkles className="h-5 w-5 text-[#3B82F6]" aria-hidden="true" />
            <div>
              <h2 className="text-base font-bold text-[#F8FAFC]">Ask the Match</h2>
              <p className="text-xs text-[#94A3B8]">
                Natural-language Q&A grounded in live backend match state
              </p>
            </div>
          </div>
          <Badge tone="warning">Backend Endpoint Missing</Badge>
        </div>

        <div className="border border-amber-500/35 bg-amber-500/8 rounded-md p-4 flex items-start gap-3">
          <AlertTriangle className="h-5 w-5 text-amber-300 shrink-0 mt-0.5" aria-hidden="true" />
          <div className="space-y-1.5 text-xs text-[#E2E8F0] leading-relaxed">
            <p className="font-semibold text-amber-200">
              AI Q&A endpoint is not yet implemented in krikbuzz-backend
            </p>
            <p className="text-[#94A3B8]">
              An audit of the Spring Boot controllers found auth, matches, scoring, scorecard,
              predictions, leaderboard, and moderated chat endpoints—plus database tables for{' '}
              <code className="text-[#F8FAFC]">commentaries</code> and{' '}
              <code className="text-[#F8FAFC]">innings_summaries</code>—but no REST or WebSocket
              endpoint for Ask the Match.
            </p>
            <p className="text-[#94A3B8]">
              Per project guidelines, KrikBuzz will not fabricate AI answers or return mock
              responses. Once the backend exposes an AI match Q&A endpoint (for example{' '}
              <code className="text-[#F8FAFC]">POST /api/matches/{publicId}/ask</code>), this
              interface can connect directly to it.
            </p>
          </div>
        </div>

        <div>
          <label htmlFor="kb-ask-input" className="block text-xs font-medium text-[#94A3B8] mb-2">
            Ask a question (disabled until backend AI endpoint is available)
          </label>
          <div className="flex gap-2">
            <input
              id="kb-ask-input"
              type="text"
              disabled
              placeholder="e.g. What is the required run rate right now?"
              className="flex-1 h-10 rounded-md border border-[#1E2D42] bg-[#080F19] px-3 text-sm text-[#64748B] cursor-not-allowed"
            />
            <button
              type="button"
              disabled
              className="h-10 px-4 rounded-md border border-[#1E2D42] bg-[#162336] text-xs font-semibold text-[#64748B] cursor-not-allowed"
            >
              Ask AI
            </button>
          </div>
          <div className="mt-3 flex flex-wrap gap-2">
            {EXAMPLE_QUESTIONS.map((q) => (
              <span
                key={q}
                className="rounded border border-[#1E2D42] bg-[#0B1422] px-2.5 py-1 text-[11px] text-[#64748B]"
              >
                {q}
              </span>
            ))}
          </div>
        </div>
      </section>

      {/* Live grounded context panel */}
      <aside className="lg:col-span-4 border border-[#1E2D42] bg-[#111C2C] rounded-md p-4 space-y-3">
        <h3 className="text-sm font-semibold text-[#F8FAFC]">Verified Live Context</h3>
        <p className="text-xs text-[#94A3B8] leading-relaxed">
          Real match facts currently streamed from the backend for <code className="text-[#F8FAFC]">{publicId}</code>:
        </p>
        <dl className="divide-y divide-[#1E2D42] text-xs">
          <div className="py-2 flex justify-between gap-2">
            <dt className="text-[#94A3B8]">Score</dt>
            <dd className="text-[#F8FAFC] font-bold tabular">
              {currentInnings ? `${currentInnings.runs}/${currentInnings.wickets} (${currentInnings.overs})` : '—'}
            </dd>
          </div>
          <div className="py-2 flex justify-between gap-2">
            <dt className="text-[#94A3B8]">Current Run Rate</dt>
            <dd className="text-[#F8FAFC] font-semibold tabular">{formatRate(crr)}</dd>
          </div>
          <div className="py-2 flex justify-between gap-2">
            <dt className="text-[#94A3B8]">Required Run Rate</dt>
            <dd className="text-[#00C896] font-semibold tabular">{formatRate(rrr)}</dd>
          </div>
          <div className="py-2 flex justify-between gap-2">
            <dt className="text-[#94A3B8]">Target</dt>
            <dd className="text-[#F8FAFC] font-semibold tabular">
              {currentInnings?.target ?? '—'}
            </dd>
          </div>
          <div className="py-2 flex justify-between gap-2">
            <dt className="text-[#94A3B8]">Last Sequence</dt>
            <dd className="text-[#94A3B8] tabular">#{lastSeq}</dd>
          </div>
        </dl>
        <p className="text-xs text-[#00C896] pt-1">{situation}</p>
      </aside>
    </div>
  )
}
