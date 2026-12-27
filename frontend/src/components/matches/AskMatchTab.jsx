import { SourceBadge } from './SourceBadge'
import { useState } from 'react'
import { apiRequest } from '../../api/client'
import { Sparkles } from 'lucide-react'
import {
  calculateRequiredRunRate,
  calculateRunRate,
  formatRate,
  getMatchSituationText,
} from '../../utils/cricket'

const EXAMPLE_QUESTIONS = [
  'What is the current match situation?',
  'Who is the top scorer?',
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
  const [question, setQuestion] = useState('')
  const [answer, setAnswer] = useState(null)
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')

  async function ask(text) {
    if (!text.trim() || pending) return
    setQuestion(text)
    setPending(true)
    setError('')
    setAnswer(null)
    try {
      const result = await apiRequest('/api/matches/' + encodeURIComponent(publicId) + '/ask', {
        method: 'POST', body: { question: text.trim() },
      })
      setAnswer(result)
    } catch (err) {
      setError(err.message || 'Could not check the scorecard. Try again.')
    } finally {
      setPending(false)
    }
  }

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

  const awayBatting = currentInnings?.battingTeamId != null
    ? currentInnings.battingTeamId === awayTeam.id
    : currentInnings?.inningsNumber === 2
  const situation = getMatchSituationText({
    currentInnings,
    previousInnings,
    battingName: awayBatting ? awayTeam.name : homeTeam.name,
    bowlingName: awayBatting ? homeTeam.name : awayTeam.name,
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
                Answers use the scorecard at the time you ask.
              </p>
            </div>
          </div>
        </div>
        <form onSubmit={(event) => { event.preventDefault(); ask(question) }}>
          <label className="block text-sm mb-2" htmlFor="match-question">Your question</label>
          <div className="flex gap-2">
            <input id="match-question" value={question} maxLength={300} disabled={pending}
              onChange={(event) => setQuestion(event.target.value)}
              placeholder="Who is the top scorer?"
              className="min-w-0 flex-1 rounded-md border border-slate-600 bg-[#080F19] px-3 py-3" />
            <button disabled={pending || !question.trim()}
              className="rounded-md bg-[#00C896] text-slate-950 font-bold px-5 disabled:opacity-50">Ask</button>
          </div>
          <div className="flex flex-wrap gap-2 mt-4">
            {EXAMPLE_QUESTIONS.map((q) => (
              <button key={q} type="button" disabled={pending} onClick={() => ask(q)}
                className="text-xs text-slate-200 rounded-full border border-slate-600 hover:border-emerald-400 px-3 py-2">
                {q}
              </button>
            ))}
          </div>
        </form>
        <p role="status" className="text-emerald-300 text-sm leading-relaxed">
          {pending ? 'Checking the scorecard...' : answer?.answer}
        </p>
        {answer && <div><SourceBadge source={answer.source} question /></div>}
        {error && <p role="alert" className="text-red-300">{error}</p>}
      </section>

      {/* Live grounded context panel */}
      <aside className="lg:col-span-4 border border-[#1E2D42] bg-[#111C2C] rounded-md p-4 space-y-3">
        <h3 className="text-sm font-semibold text-[#F8FAFC]">Verified Live Context</h3>
        <p className="text-xs text-[#94A3B8] leading-relaxed">
          Live match <code className="text-[#F8FAFC]">{publicId}</code>:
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
