import { decodeJwtExpiry } from './format'

const key = 'krikbuzz.accessToken'

export function saveSession(token) {
  try {
    if (token) sessionStorage.setItem(key, token)
    else sessionStorage.removeItem(key)
  } catch {
    // Sign-in still works in memory when browser storage is disabled.
  }
}

export function readSession() {
  try {
    const token = sessionStorage.getItem(key)
    if (decodeJwtExpiry(token) > Date.now()) return token
    if (token) saveSession(null)
  } catch {
    // Storage may be blocked by browser settings.
  }
  return null
}
