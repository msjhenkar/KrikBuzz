import { afterEach, expect, it, vi } from 'vitest'
import { readSession, saveSession } from '../utils/session'

afterEach(() => vi.unstubAllGlobals())

it('restores a valid token after reload and clears it on logout', async () => {
  const data = new Map()
  vi.stubGlobal('sessionStorage', {
    getItem: key => data.get(key),
    setItem: (key, value) => data.set(key, value),
    removeItem: key => data.delete(key),
  })
  const token = 'header.' + btoa(JSON.stringify({ exp: Math.floor(Date.now() / 1000) + 60 })) + '.signature'
  saveSession(token)
  vi.resetModules()
  const reloaded = await import('../utils/session')
  expect(reloaded.readSession()).toBe(token)
  reloaded.saveSession(null)
  expect(readSession()).toBeNull()
  for (const invalid of ['invalid', 'header.' + btoa('{"exp":1}') + '.signature']) {
    saveSession(invalid)
    expect(readSession()).toBeNull()
    expect(data.size).toBe(0)
  }
})

it('allows memory-only login if storage is blocked', () => {
  vi.stubGlobal('sessionStorage', null)
  expect(() => saveSession('token')).not.toThrow()
  expect(readSession()).toBeNull()
})
