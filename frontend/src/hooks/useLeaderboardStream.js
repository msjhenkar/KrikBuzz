import { useCallback, useEffect, useRef, useState } from 'react'
import { buildWsUrl, computeBackoffDelay } from '../utils/wsRecovery'

const WS_BASE = import.meta.env.VITE_WS_BASE_URL || ''

/**
 * Connects to the backend native WebSocket leaderboard/prediction-window stream:
 *   /ws?matchId={publicId}&leaderboard=true
 *
 * Receives snapshots on connection, when play opens, when an over starts, and when an over finishes.
 */
export function useLeaderboardStream(matchId, { enabled = true, onRunChanged } = {}) {
  const [status, setStatus] = useState(enabled && matchId ? 'connecting' : 'disconnected')
  const [board, setBoard] = useState(null)
  const [previousRunId, setPreviousRunId] = useState(null)
  const [reconnectAttempt, setReconnectAttempt] = useState(0)
  const [manualTrigger, setManualTrigger] = useState(0)

  const currentRunIdRef = useRef(null)
  const onRunChangedRef = useRef(onRunChanged)
  onRunChangedRef.current = onRunChanged

  const reconnectNow = useCallback(() => {
    setReconnectAttempt(0)
    setManualTrigger((n) => n + 1)
  }, [])

  useEffect(() => {
    if (!enabled || !matchId) {
      setStatus('disconnected')
      return undefined
    }

    let cancelled = false
    let socket = null
    let reconnectTimer = null
    let attempt = 0

    currentRunIdRef.current = null
    setBoard(null)
    setPreviousRunId(null)

    const connect = () => {
      if (cancelled) return
      setStatus(attempt === 0 ? 'connecting' : 'reconnecting')
      const url = buildWsUrl(`/ws?matchId=${encodeURIComponent(matchId)}&leaderboard=true`, WS_BASE)

      try {
        socket = new WebSocket(url)
      } catch {
        scheduleReconnect()
        return
      }

      socket.onopen = () => {
        if (cancelled) {
          socket.close()
          return
        }
        attempt = 0
        setReconnectAttempt(0)
        setStatus('live')
      }

      socket.onmessage = (event) => {
        if (cancelled) return
        let update
        try {
          update = JSON.parse(event.data)
        } catch {
          return
        }
        if (update?.type !== 'leaderboard') return

        if (currentRunIdRef.current != null && update.runId !== currentRunIdRef.current) {
          const prev = currentRunIdRef.current
          setPreviousRunId(prev)
          if (onRunChangedRef.current) {
            onRunChangedRef.current(update.runId, prev)
          }
        }
        currentRunIdRef.current = update.runId
        setBoard(update)
        setStatus('live')
      }

      socket.onclose = () => {
        if (cancelled) return
        scheduleReconnect()
      }
    }

    const scheduleReconnect = () => {
      if (cancelled) return
      attempt += 1
      setReconnectAttempt(attempt)
      setStatus('reconnecting')
      const delay = computeBackoffDelay(attempt - 1, { baseMs: 750, maxMs: 15000 })
      reconnectTimer = setTimeout(connect, delay)
    }

    connect()

    return () => {
      cancelled = true
      if (reconnectTimer) clearTimeout(reconnectTimer)
      if (socket) {
        socket.onopen = null
        socket.onmessage = null
        socket.onerror = null
        socket.onclose = null
        if (socket.readyState === WebSocket.OPEN || socket.readyState === WebSocket.CONNECTING) {
          socket.close(1000, 'Match changed or unmounted')
        }
      }
    }
  }, [matchId, enabled, manualTrigger])

  return {
    status,
    isLive: status === 'live',
    board,
    previousRunId,
    reconnectAttempt,
    reconnectNow,
  }
}
