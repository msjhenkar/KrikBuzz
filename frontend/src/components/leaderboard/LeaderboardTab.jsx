import { useState } from 'react'
import { History, Trophy } from 'lucide-react'
import { useAuth } from '../../context/AuthContext'
import { useLeaderboardHistoryQuery } from '../../hooks/useMatchData'
import { cn } from '../../utils/format'
import { Badge } from '../ui/Badge'
import { Button } from '../ui/Button'
import { ConnectionStatus } from '../ui/ConnectionStatus'
import { Skeleton } from '../ui/Skeleton'
import { StateNotice } from '../ui/StateNotice'

export function LeaderboardTab({
  publicId,
  board,
  previousRunId,
  streamStatus,
  reconnectAttempt,
  onReconnect,
}) {
  const { user } = useAuth()
  const [viewPrevious, setViewPrevious] = useState(false)

  const historyQuery = useLeaderboardHistoryQuery(
    publicId,
    viewPrevious ? previousRunId : null
  )

  const rows = viewPrevious ? historyQuery.data || [] : board?.leaderboard || []
  const isLoading = viewPrevious ? historyQuery.isLoading : !board

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-2.5 flex-wrap">
          <Trophy className="h-4 w-4 text-[#00C896]" aria-hidden="true" />
          <h2 className="text-sm font-semibold text-[#F8FAFC]">
            {viewPrevious ? `Previous Match Run #${previousRunId}` : `Live Standings${board?.runId ? ` · Run #${board.runId}` : ''}`}
          </h2>
          {!viewPrevious && board?.next && (
            <Badge tone="primary" className="tabular">
              Next: Inn {board.next.innings}, Ov {board.next.over}
            </Badge>
          )}
        </div>

        <div className="flex items-center gap-2">
          {previousRunId != null && (
            <Button
              variant={viewPrevious ? 'primary' : 'secondary'}
              size="sm"
              onClick={() => setViewPrevious((v) => !v)}
            >
              <History className="h-3.5 w-3.5" aria-hidden="true" />
              <span>{viewPrevious ? 'Back to Live' : 'Last Match Run'}</span>
            </Button>
          )}
          <ConnectionStatus
            status={streamStatus}
            reconnectAttempt={reconnectAttempt}
            onReconnect={onReconnect}
          />
        </div>
      </div>

      <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md overflow-hidden">
        {isLoading ? (
          <div className="p-4 space-y-3">
            <Skeleton className="h-8 w-full" />
            <Skeleton className="h-8 w-full" />
            <Skeleton className="h-8 w-full" />
          </div>
        ) : viewPrevious && historyQuery.isError ? (
          <div className="p-4">
            <StateNotice
              tone="error"
              title="Could not load previous standings"
              description="The historical run leaderboard could not be retrieved."
              compact
            />
          </div>
        ) : rows.length === 0 ? (
          <div className="p-6">
            <StateNotice
              icon={Trophy}
              title="No standings yet"
              description="Rankings update live as soon as the first predicted over completes. Ties break by exact picks, then user ID."
            />
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-[#1E2D42] bg-[#0D1726] text-[11px] uppercase tracking-wider text-[#64748B]">
                <tr>
                  <th className="px-4 py-3 font-semibold w-16">Rank</th>
                  <th className="px-4 py-3 font-semibold">Fan</th>
                  <th className="px-4 py-3 font-semibold text-right">Exact / Total</th>
                  <th className="px-4 py-3 font-semibold text-right">Points</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#1E2D42]">
                {rows.map((row) => {
                  const isCurrentUser = user && row.userId === user.id
                  return (
                    <tr
                      key={row.userId}
                      className={cn(
                        'transition-colors',
                        isCurrentUser
                          ? 'bg-[#00C896]/10 hover:bg-[#00C896]/14'
                          : 'hover:bg-[#162336]/50'
                      )}
                    >
                      <td className="px-4 py-3 tabular font-bold text-[#94A3B8]">
                        <span
                          className={cn(
                            row.rank === 1
                              ? 'text-[#00C896]'
                              : row.rank === 2
                                ? 'text-[#60A5FA]'
                                : 'text-[#94A3B8]'
                          )}
                        >
                          #{row.rank}
                        </span>
                      </td>
                      <td className="px-4 py-3 font-medium text-[#F8FAFC]">
                        <span className="inline-flex items-center gap-2">
                          <span>{row.name}</span>
                          {isCurrentUser && <Badge tone="primary">You</Badge>}
                        </span>
                      </td>
                      <td className="px-4 py-3 text-right text-[#94A3B8] tabular">
                        {row.correctPredictions}/{row.totalPredictions}
                      </td>
                      <td className="px-4 py-3 text-right font-extrabold text-[#F8FAFC] tabular">
                        {row.points}
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  )
}
