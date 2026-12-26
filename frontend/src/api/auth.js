import { apiRequest } from './client'

export function signup({ displayName, email, password }) {
  return apiRequest('/api/auth/signup', {
    method: 'POST',
    auth: false,
    body: { displayName, email, password },
  })
}

export function login({ email, password }) {
  return apiRequest('/api/auth/login', {
    method: 'POST',
    auth: false,
    body: { email, password },
  })
}

export function fetchCurrentUser() {
  return apiRequest('/api/auth/me', {
    method: 'GET',
    auth: true,
  })
}
