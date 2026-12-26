import { apiRequest } from './client'

export function fetchChatHistory(publicId, { since, limit = 50 } = {}) {
  const params = new URLSearchParams({ limit: String(limit) })
  if (since != null) params.set('since', String(since))
  return apiRequest(`/api/matches/${encodeURIComponent(publicId)}/chat?${params.toString()}`, {
    auth: false,
  })
}

export function postChatMessage(publicId, text) {
  return apiRequest(`/api/matches/${encodeURIComponent(publicId)}/chat`, {
    method: 'POST',
    auth: true,
    body: { text },
  })
}
