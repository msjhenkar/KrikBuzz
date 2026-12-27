const API_BASE = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/+$/, '')

let currentToken = null
let onUnauthorizedHandler = null

export function setAuthToken(token) {
  currentToken = token || null
}

export function getAuthToken() {
  return currentToken
}

export function setUnauthorizedHandler(handler) {
  onUnauthorizedHandler = handler
}

export class ApiError extends Error {
  constructor(status, message, data = null, headers = null) {
    super(message || `Request failed with status ${status}`)
    this.name = 'ApiError'
    this.status = status
    this.data = data
    this.validationErrors = data?.validationErrors || {}
    this.retryAfter = headers?.get ? Number(headers.get('Retry-After')) || null : null
  }
}

export async function apiRequest(path, options = {}) {
  const {
    method = 'GET',
    body,
    headers = {},
    auth = true,
    signal,
    ignoreUnauthorized = false,
  } = options

  const finalHeaders = {
    Accept: 'application/json',
    ...headers,
  }

  if (body !== undefined) {
    finalHeaders['Content-Type'] = 'application/json'
  }

  if (auth && currentToken) {
    finalHeaders.Authorization = `Bearer ${currentToken}`
  }

  const response = await fetch(`${API_BASE}${path}`, {
    method,
    headers: finalHeaders,
    body: body !== undefined ? JSON.stringify(body) : undefined,
    signal,
  })

  if (response.status === 204) return null

  const contentType = response.headers.get('content-type') || ''
  let data = null
  if (contentType.includes('application/json')) {
    try {
      data = await response.json()
    } catch {
      data = null
    }
  } else {
    const text = await response.text().catch(() => '')
    data = text ? { message: text } : null
  }

  if (!response.ok) {
    if (response.status === 401 && auth && currentToken && finalHeaders.Authorization === `Bearer ${currentToken}` && !ignoreUnauthorized && onUnauthorizedHandler) {
      onUnauthorizedHandler()
    }
    const message =
      data?.message ||
      data?.error ||
      (response.status === 401 ? 'Authentication required.' : `Request failed (${response.status})`)
    throw new ApiError(response.status, message, data, response.headers)
  }

  return data
}
