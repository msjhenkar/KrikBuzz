import { apiRequest } from './client'

export function fetchMyPrediction(publicId, { runId, next }) {
  const params = new URLSearchParams({ runId, innings: next.innings, over: next.over })
  return apiRequest(`/api/matches/${encodeURIComponent(publicId)}/predictions/me?${params}`, {
    method: 'GET',
    auth: true,
  })
}

export function submitPrediction(publicId, { innings, over, bucket, runId }) {
  const body = { innings, over, bucket }
  if (runId != null) body.runId = runId
  return apiRequest(`/api/matches/${encodeURIComponent(publicId)}/predictions`, {
    method: 'POST',
    auth: true,
    body,
  })
}

export function fetchLeaderboard(publicId, { runId } = {}) {
  const params = new URLSearchParams()
  if (runId != null) params.set('runId', String(runId))
  const suffix = params.toString() ? `?${params.toString()}` : ''
  return apiRequest(`/api/matches/${encodeURIComponent(publicId)}/leaderboard${suffix}`, {
    auth: false,
  })
}
