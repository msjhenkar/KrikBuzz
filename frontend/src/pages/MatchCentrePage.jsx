import { useCallback, useEffect, useMemo, useState } from 'react'
import { useParams, useSearchParams } from 'react-router-dom'
import { useQueryClient } from '@tanstack/react-query'
import {
  Activity,
  BarChart3,
  ListOrdered,
  MessageSquare,
  RefreshCw,
  Sparkles,
  Target,
  Trophy,
} from 'lucide-react'
import { useAuth } from '../context/AuthContext'
import { useBallStream } from '../hooks/useBallStream'
import { useChatStream } from '../hooks/useChatStream'
import { useLeaderboardStream } from '../hooks/useLeaderboardStream'
import {
  useMatchDetailQuery,
  useMatchesQuery,
  useMatchScoreQuery,
  useScorecardQuery,
} from '../hooks/useMatchData'
import { deriveLiveStateFromBalls, resolveTeamMeta } from '../utils/cricket'
import { cn } from '../utils/format'
import { MatchHeader } from '../components/matches/MatchHeader'
import { OverviewTab } from '../components/matches/OverviewTab'
import { ScorecardTab } from '../components/matches/ScorecardTab'
import { BallByBallTab } from '../components/matches/BallByBallTab'
import { AskMatchTab } from '../components/matches/AskMatchTab'
import { PredictionsTab } from '../components/predictions/PredictionsTab'
import { LeaderboardTab } from '../components/leaderboard/LeaderboardTab'
import { LiveChatTab } from '../components/chat/LiveChatTab'

const TABS = [
  { id: 'overview', label: 'Overview', icon: Activity },
  { id: 'scorecard', label: 'Scorecard', icon: BarChart3 },
  { id: 'balls', label: 'Ball-by-Ball', icon: ListOrdered },
  { id: 'predictions', label: 'Predictions', icon: Target },
  { id: 'leaderboard', label: 'Leaderboard', icon: Trophy },
  { id: 'chat', label: 'Live Chat', icon: MessageSquare },
  { id: 'ask', label: 'Ask the Match', icon: Sparkles },
]

const VALID_TAB_IDS = new Set(TABS.map((t) => t.id))

export function MatchCentrePage() {
  const { publicId = 'demo' } = useParams()
  const [searchParams, setSearchParams] = useSearchParams()
  const queryClient = useQueryClient()
  const { isAuthenticated } = useAuth()

  const rawTab = searchParams.get('tab') || 'overview'
  const activeTab = VALID_TAB_IDS.has(rawTab) ? rawTab : 'overview'

  const [chatActivated, setChatActivated] = useState(activeTab === 'chat')
  const [restartBanner, setRestartBanner] = useState(null)

  useEffect(() => {
    if (activeTab === 'chat') setChatActivated(true)
  }, [activeTab])

  // Reset chat activation banner when switching matches
  useEffect(() => {
    setRestartBanner(null)
    setChatActivated(activeTab === 'chat')
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [publicId])

  const selectTab = useCallback(
    (tabId) => {
      const next = new URLSearchParams(searchParams)
      if (tabId === 'overview') next.delete('tab')
      else next.set('tab', tabId)
      setSearchParams(next, { replace: true })
    },
    [searchParams, setSearchParams]
  )

  // Public match directory fallback (works for guests without triggering 401!)
  const matchesListQuery = useMatchesQuery({ status: 'all', page: 0, size: 50 })
  const listMatchMeta = useMemo(
    () => matchesListQuery.data?.content?.find((m) => m.publicId === publicId) || null,
    [matchesListQuery.data, publicId]
  )

  // Authenticated REST detail / score / scorecard queries
  const matchDetailQuery = useMatchDetailQuery(publicId, { enabled: isAuthenticated })
  const matchScoreQuery = useMatchScoreQuery(publicId, { enabled: isAuthenticated })
  const scorecardQuery = useScorecardQuery(publicId, { enabled: isAuthenticated })

  const matchMeta = matchDetailQuery.data || listMatchMeta

  const handleNewBall = useCallback(() => {
    if (isAuthenticated) {
      queryClient.invalidateQueries({ queryKey: ['match-score', publicId] })
      queryClient.invalidateQueries({ queryKey: ['scorecard', publicId] })
    }
  }, [isAuthenticated, publicId, queryClient])

  const handleRunChanged = useCallback(
    (nextRunId, prevRunId) => {
      setRestartBanner(`Demo loop restarted: Run #${prevRunId} finished. Now live on Run #${nextRunId}.`)
      if (isAuthenticated) {
        queryClient.invalidateQueries({ queryKey: ['match-score', publicId] })
        queryClient.invalidateQueries({ queryKey: ['scorecard', publicId] })
      }
      queryClient.invalidateQueries({ queryKey: ['matches'] })
    },
    [isAuthenticated, publicId, queryClient]
  )

  // Dedicated native WebSocket streams (matching BallSocketController.java)
  const ballStream = useBallStream(publicId, {
    enabled: Boolean(publicId),
    onNewBall: handleNewBall,
  })

  const leaderboardStream = useLeaderboardStream(publicId, {
    enabled: Boolean(publicId),
    onRunChanged: handleRunChanged,
  })

  const chatStream = useChatStream(publicId, {
    enabled: Boolean(publicId) && chatActivated,
  })

  // Derive live score from public ball stream; overlay richer authenticated LiveScore when present
  const derived = useMemo(
    () =>
      deriveLiveStateFromBalls(ballStream.balls, {
        oversPerInnings: matchMeta?.oversPerInnings || 20,
        matchPublicId: publicId,
      }),
    [ballStream.balls, matchMeta?.oversPerInnings, publicId]
  )

  const authScoreInnings = matchScoreQuery.data?.innings || []
  const currentInnings =
    (authScoreInnings.length > 0 ? authScoreInnings[authScoreInnings.length - 1] : null) ||
    derived.currentInnings
  const previousInnings =
    (authScoreInnings.length >= 2 ? authScoreInnings[authScoreInnings.length - 2] : null) ||
    derived.previousInnings

  const scorecardInnings = scorecardQuery.data?.innings || []
  const homeTeam = resolveTeamMeta(publicId, matchMeta?.homeTeamId, true, scorecardInnings)
  const awayTeam = resolveTeamMeta(publicId, matchMeta?.awayTeamId, false, scorecardInnings)

  const currentInningsBalls = useMemo(() => {
    if (!currentInnings?.inningsId) return ballStream.balls
    return ballStream.balls.filter((b) => b.inningsId === currentInnings.inningsId)
  }, [ballStream.balls, currentInnings?.inningsId])

  const lastSeq = Math.max(ballStream.lastSeq || 0, matchScoreQuery.data?.lastSeq || 0)

  return (
    <div>
      {/* Broadcast Scoreboard Header */}
      <MatchHeader
        publicId={publicId}
        matchMeta={matchMeta}
        homeTeam={homeTeam}
        awayTeam={awayTeam}
        currentInnings={currentInnings}
        previousInnings={previousInnings}
        recentBalls={currentInningsBalls}
        streamStatus={ballStream.status}
        reconnectAttempt={ballStream.reconnectAttempt}
        onReconnect={ballStream.reconnectNow}
        lastSeq={lastSeq}
        lastProcessingMs={ballStream.lastProcessingMs}
        activeRunId={leaderboardStream.board?.runId}
      />

      {/* Demo restart notification banner */}
      {restartBanner && (
        <div className="border-b border-[#3B82F6]/35 bg-[#3B82F6]/10">
          <div className="max-w-7xl mx-auto px-4 sm:px-6 py-2 flex items-center justify-between gap-3 text-xs text-[#93C5FD]">
            <span className="inline-flex items-center gap-2">
              <RefreshCw className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
              <span>{restartBanner}</span>
            </span>
            <button
              type="button"
              onClick={() => setRestartBanner(null)}
              className="underline hover:text-[#F8FAFC]"
            >
              Dismiss
            </button>
          </div>
        </div>
      )}

      {/* Horizontal Tab Bar */}
      <div className="border-b border-[#1E2D42] bg-[#0B1422] sticky top-14 z-30">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 overflow-x-auto">
          <div className="flex items-center gap-1 min-w-max" role="tablist" aria-label="Match centre sections">
            {TABS.map((tab) => {
              const Icon = tab.icon
              const active = activeTab === tab.id
              return (
                <button
                  key={tab.id}
                  type="button"
                  role="tab"
                  aria-selected={active}
                  onClick={() => selectTab(tab.id)}
                  className={cn(
                    'relative h-11 px-3.5 inline-flex items-center gap-1.5 text-xs sm:text-sm font-medium whitespace-nowrap transition-colors',
                    active ? 'text-[#F8FAFC]' : 'text-[#94A3B8] hover:text-[#F8FAFC]'
                  )}
                >
                  <Icon className={cn('h-3.5 w-3.5', active ? 'text-[#00C896]' : 'text-[#64748B]')} aria-hidden="true" />
                  <span>{tab.label}</span>
                  {active && (
                    <span className="absolute bottom-0 left-2 right-2 h-0.5 bg-[#00C896]" aria-hidden="true" />
                  )}
                </button>
              )
            })}
          </div>
        </div>
      </div>

      {/* Active Tab Panel */}
      <div className="max-w-7xl mx-auto px-4 sm:px-6 py-6" role="tabpanel">
        {activeTab === 'overview' && (
          <OverviewTab
            currentInnings={currentInnings}
            previousInnings={previousInnings}
            inningsBalls={currentInningsBalls}
            board={leaderboardStream.board}
            homeTeam={homeTeam}
            awayTeam={awayTeam}
            scorecard={scorecardQuery.data}
            streamStatus={ballStream.status}
            lastSeq={lastSeq}
            onSelectTab={selectTab}
            isAuthenticated={isAuthenticated}
          />
        )}

        {activeTab === 'scorecard' && (
          <ScorecardTab
            scorecard={scorecardQuery.data}
            isLoading={scorecardQuery.isLoading}
            error={scorecardQuery.error}
            onRefresh={() => scorecardQuery.refetch()}
          />
        )}

        {activeTab === 'balls' && (
          <BallByBallTab publicId={publicId} balls={ballStream.balls} />
        )}

        {activeTab === 'predictions' && (
          <PredictionsTab
            publicId={publicId}
            board={leaderboardStream.board}
            streamStatus={leaderboardStream.status}
            reconnectAttempt={leaderboardStream.reconnectAttempt}
            onReconnect={leaderboardStream.reconnectNow}
          />
        )}

        {activeTab === 'leaderboard' && (
          <LeaderboardTab
            publicId={publicId}
            board={leaderboardStream.board}
            previousRunId={leaderboardStream.previousRunId}
            streamStatus={leaderboardStream.status}
            reconnectAttempt={leaderboardStream.reconnectAttempt}
            onReconnect={leaderboardStream.reconnectNow}
          />
        )}

        {activeTab === 'chat' && (
          <LiveChatTab
            publicId={publicId}
            messages={chatStream.messages}
            streamStatus={chatStream.status}
            reconnectAttempt={chatStream.reconnectAttempt}
            onReconnect={chatStream.reconnectNow}
          />
        )}

        {activeTab === 'ask' && (
          <AskMatchTab
            publicId={publicId}
            homeTeam={homeTeam}
            awayTeam={awayTeam}
            currentInnings={currentInnings}
            previousInnings={previousInnings}
            lastSeq={lastSeq}
            matchMeta={matchMeta}
          />
        )}
      </div>
    </div>
  )
}
