import { apiRequest } from './client'

export function fetchHealth() {
  return apiRequest('/api/health', { auth: false })
}

export function fetchMatches({ status, page = 0, size = 20 } = {}) {
  const params = new URLSearchParams()
  if (status && status !== 'all') params.set('status', status)
  params.set('page', String(page))
  params.set('size', String(size))
  return apiRequest(`/api/matches?${params.toString()}`, { auth: false })
}

export function fetchMatch(publicId) {
  return apiRequest(`/api/matches/${encodeURIComponent(publicId)}`, {
    ignoreUnauthorized: true,
  })
}

export function fetchMatchScore(publicId) {
  return apiRequest(`/api/matches/${encodeURIComponent(publicId)}/score`, {
    ignoreUnauthorized: true,
  })
}

export function fetchRunDeliveries(publicId, { beforeRun, signal } = {}) {
  const query = beforeRun == null ? '' : '?beforeRun=' + encodeURIComponent(beforeRun)
  return apiRequest('/api/matches/' + encodeURIComponent(publicId) + '/deliveries' + query, {
    auth: false, signal,
  })
}

export function fetchBallsSince(publicId, since = 0, signal) {
  const params = new URLSearchParams({ since: String(since) })
  return apiRequest(`/api/matches/${encodeURIComponent(publicId)}/balls?${params.toString()}`, {
    auth: false,
    signal,
  })
}

export function fetchScorecard(publicId) {
  return apiRequest(`/api/matches/${encodeURIComponent(publicId)}/scorecard`, {
    ignoreUnauthorized: true,
  })
}

export function simulateDemoBall(publicId) {
  return apiRequest(`/api/matches/${encodeURIComponent(publicId)}/simulate`, {
    method: 'POST',
    auth: true,
  })
}
