import { useState } from 'react'
import { Info, MessageSquare, Trophy } from 'lucide-react'
import { useChatStream } from '../../hooks/useChatStream'
import { useLeaderboardStream } from '../../hooks/useLeaderboardStream'
import { useMatchesQuery } from '../../hooks/useMatchData'
import { formatTime } from '../../utils/format'
import { Badge } from '../../components/ui/Badge'
import { ConnectionStatus } from '../../components/ui/ConnectionStatus'
import { StateNotice } from '../../components/ui/StateNotice'

export function AdminMonitorPage() {
  const matchesQuery = useMatchesQuery({ status: 'all', page: 0, size: 50 })
  const matches = matchesQuery.data?.content || []
  const [selectedMatchId, setSelectedMatchId] = useState('demo')

  const chat = useChatStream(selectedMatchId, { enabled: Boolean(selectedMatchId) })
  const leaderboard = useLeaderboardStream(selectedMatchId, { enabled: Boolean(selectedMatchId) })

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div className="w-full sm:w-64">
          <label htmlFor="mon-match" className="block text-xs font-medium text-[#94A3B8] mb-1">
            Monitor match
          </label>
          <select
            id="mon-match"
            value={selectedMatchId}
            onChange={(e) => setSelectedMatchId(e.target.value)}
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

        <Badge tone="secondary">Read-only Monitor</Badge>
      </div>

      <StateNotice
        compact
        tone="info"
        icon={Info}
        title="Automated chat moderation is active on the backend"
        description="Only approved messages appear below. No admin delete, mute, or ban endpoints exist yet in krikbuzz-backend, and posting requires the FAN role."
      />

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5">
        {/* Chat Stream */}
        <section className="lg:col-span-7 border border-[#1E2D42] bg-[#111C2C] rounded-md flex flex-col h-[460px]">
          <div className="px-4 py-3 border-b border-[#1E2D42] bg-[#0D1726] flex items-center justify-between">
            <div className="flex items-center gap-2">
              <MessageSquare className="h-4 w-4 text-[#00C896]" aria-hidden="true" />
              <h2 className="text-sm font-semibold text-[#F8FAFC]">Approved Chat Stream</h2>
            </div>
            <ConnectionStatus
              status={chat.status}
              reconnectAttempt={chat.reconnectAttempt}
              onReconnect={chat.reconnectNow}
            />
          </div>

          <div className="flex-1 overflow-y-auto p-3 space-y-2.5">
            {chat.messages.length === 0 ? (
              <p className="text-xs text-[#64748B] text-center py-12">
                No approved messages yet on {selectedMatchId}.
              </p>
            ) : (
              chat.messages.map((msg) => (
                <article key={msg.id} className="rounded border border-[#1E2D42] bg-[#0B1422] px-3 py-2 text-xs">
                  <div className="flex items-baseline justify-between gap-2 mb-0.5">
                    <span className="font-semibold text-[#F8FAFC]">
                      {msg.name}{' '}
                      <span className="text-[10px] text-[#64748B] font-normal tabular">
                        #{msg.userId}
                      </span>
                    </span>
                    <time className="text-[10px] text-[#64748B] tabular">
                      {formatTime(msg.createdAt)}
                    </time>
                  </div>
                  <p className="text-[#CBD5E1] break-words">{msg.text}</p>
                </article>
              ))
            )}
          </div>
        </section>

        {/* Leaderboard Stream */}
        <section className="lg:col-span-5 border border-[#1E2D42] bg-[#111C2C] rounded-md flex flex-col h-[460px]">
          <div className="px-4 py-3 border-b border-[#1E2D42] bg-[#0D1726] flex items-center justify-between">
            <div className="flex items-center gap-2">
              <Trophy className="h-4 w-4 text-[#3B82F6]" aria-hidden="true" />
              <h2 className="text-sm font-semibold text-[#F8FAFC]">Live Standings</h2>
            </div>
            <ConnectionStatus
              status={leaderboard.status}
              reconnectAttempt={leaderboard.reconnectAttempt}
              onReconnect={leaderboard.reconnectNow}
            />
          </div>

          <div className="px-4 py-2 border-b border-[#1E2D42] bg-[#0B1422] text-[11px] text-[#94A3B8] tabular flex items-center justify-between">
            <span>Run #{leaderboard.board?.runId ?? '—'}</span>
            <span>
              {leaderboard.board?.next
                ? `Open: Inn ${leaderboard.board.next.innings}, Ov ${leaderboard.board.next.over}`
                : 'Window closed'}
            </span>
          </div>

          <div className="flex-1 overflow-y-auto">
            {leaderboard.board?.leaderboard?.length ? (
              <ul className="divide-y divide-[#1E2D42]">
                {leaderboard.board.leaderboard.map((row) => (
                  <li key={row.userId} className="px-4 py-2.5 flex items-center justify-between text-xs">
                    <div className="flex items-center gap-2.5 min-w-0">
                      <span className="w-6 font-bold text-[#94A3B8] tabular">#{row.rank}</span>
                      <span className="font-medium text-[#F8FAFC] truncate">{row.name}</span>
                    </div>
                    <span className="tabular text-[#94A3B8] shrink-0">
                      <strong className="text-[#00C896]">{row.points}</strong> pts ·{' '}
                      {row.correctPredictions}/{row.totalPredictions}
                    </span>
                  </li>
                ))}
              </ul>
            ) : (
              <p className="text-xs text-[#64748B] text-center py-12">
                No leaderboard entries yet for this run.
              </p>
            )}
          </div>
        </section>
      </div>
    </div>
  )
}
