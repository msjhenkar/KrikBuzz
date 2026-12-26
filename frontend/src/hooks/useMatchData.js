import { useQuery } from '@tanstack/react-query'
import {
  fetchHealth,
  fetchMatch,
  fetchMatches,
  fetchMatchScore,
  fetchScorecard,
} from '../api/matches'
import { fetchLeaderboard } from '../api/predictions'

export function useHealthQuery() {
  return useQuery({
    queryKey: ['health'],
    queryFn: fetchHealth,
    staleTime: 60_000,
    retry: 1,
  })
}

export function useMatchesQuery({ status = 'all', page = 0, size = 20 } = {}) {
  return useQuery({
    queryKey: ['matches', { status, page, size }],
    queryFn: () => fetchMatches({ status, page, size }),
    staleTime: 15_000,
    refetchInterval: 30_000,
  })
}

/**
 * Authenticated match metadata query.
 * Note: In the current backend SecurityConfig, GET /api/matches/{publicId} requires auth.
 */
export function useMatchDetailQuery(publicId, { enabled = false } = {}) {
  return useQuery({
    queryKey: ['match', publicId],
    queryFn: () => fetchMatch(publicId),
    enabled: Boolean(publicId) && enabled,
    staleTime: 30_000,
    retry: false,
  })
}

/**
 * Authenticated live score snapshot query.
 * Note: In the current backend SecurityConfig, GET /api/matches/{publicId}/score requires auth.
 */
export function useMatchScoreQuery(publicId, { enabled = false } = {}) {
  return useQuery({
    queryKey: ['match-score', publicId],
    queryFn: () => fetchMatchScore(publicId),
    enabled: Boolean(publicId) && enabled,
    staleTime: 5_000,
    retry: false,
  })
}

/**
 * Authenticated match scorecard query.
 * Note: In the current backend SecurityConfig, GET /api/matches/{publicId}/scorecard requires auth.
 */
export function useScorecardQuery(publicId, { enabled = false } = {}) {
  return useQuery({
    queryKey: ['scorecard', publicId],
    queryFn: () => fetchScorecard(publicId),
    enabled: Boolean(publicId) && enabled,
    staleTime: 8_000,
    retry: false,
  })
}

export function useLeaderboardHistoryQuery(publicId, runId) {
  return useQuery({
    queryKey: ['leaderboard-history', publicId, runId],
    queryFn: () => fetchLeaderboard(publicId, { runId }),
    enabled: Boolean(publicId) && runId != null,
    staleTime: 60_000,
  })
}
