import { useCallback, useEffect, useRef, useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { fetchRunDeliveries } from '../api/matches'
import {
  buildWsUrl,
  computeBackoffDelay,
  appendLiveDelivery,
} from '../utils/wsRecovery'

const WS_BASE = import.meta.env.VITE_WS_BASE_URL || ''

export function useBallStream(matchId, { enabled = true, preview = false, onNewBall } = {}) {
  const [status, setStatus] = useState(enabled && matchId ? 'connecting' : 'disconnected')
  const [snapshot, setSnapshot] = useState(null)
  const queryClient = useQueryClient()
  useEffect(() => {
    if (!snapshot?.runNumber) return
    queryClient.invalidateQueries({ queryKey: ['matches'] })
    queryClient.invalidateQueries({ queryKey: ['match', matchId] })
  }, [queryClient, matchId, snapshot?.runNumber])
  const [lastUpdatedAt, setLastUpdatedAt] = useState(null)
  const [reconnectAttempt, setReconnectAttempt] = useState(0)
  const [lastProcessingMs, setLastProcessingMs] = useState(null)
  const [manualTrigger, setManualTrigger] = useState(0)

  const commentaryRef = useRef(false)
  const notifyView = useRef(null)
  const setCommentary = useCallback((enabled) => {
    commentaryRef.current = enabled
    notifyView.current?.()
  }, [])

  const onNewBallRef = useRef(onNewBall)
  onNewBallRef.current = onNewBall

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

    let current = null
    const controller = new AbortController()
    setSnapshot(null)
    setLastUpdatedAt(null)
    setLastProcessingMs(null)

    // Switching tabs should not reconnect or replay the match.
    const updateView = () => {
      if (preview || socket?.readyState !== WebSocket.OPEN) return
      socket.send(document.hidden ? 'hidden' : commentaryRef.current ? 'commentary' : 'match')
    }
    notifyView.current = updateView
    document.addEventListener('visibilitychange', updateView)

    const connect = () => {
      if (cancelled) return
      setStatus(attempt === 0 ? 'connecting' : 'reconnecting')
      const cursor = current.lastSeq
      const wsPath = `/ws?matchId=${encodeURIComponent(matchId)}&since=${cursor}`
      const url = buildWsUrl(wsPath + (preview ? '&preview=true' : ''), WS_BASE)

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
        updateView()
        setStatus('live')
      }

      socket.onmessage = (event) => {
        if (cancelled) return
        let payload
        try {
          payload = JSON.parse(event.data)
        } catch {
          return
        }
        if (payload?.type !== 'ball' || typeof payload.seq !== 'number') return

        const started = performance.now()
        const next = appendLiveDelivery(current, payload)
        if (!next) {
          // A gap may span multiple completed runs. Refresh only the active run.
          current = null
          socket.onmessage = null
          socket.close()
          return
        }
        if (next === current) return
        current = next
        setSnapshot(next)
        setLastUpdatedAt(Date.now())
        setLastProcessingMs(Number((performance.now() - started).toFixed(2)))
        onNewBallRef.current?.(payload, payload.seq)
      }

      socket.onerror = () => {
        // onclose always follows and handles backoff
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
      const delay = computeBackoffDelay(attempt - 1, { baseMs: 600, maxMs: 15000 })
      reconnectTimer = setTimeout(current ? connect : start, delay)
    }

    // Never fall back to replaying the entire match archive on initialization.
    async function start() {
      if (cancelled) return
      setStatus(attempt ? 'reconnecting' : 'connecting')
      try {
        const data = await fetchRunDeliveries(matchId, { signal: controller.signal })
        if (cancelled) return
        if (!Array.isArray(data?.balls) || !Number.isSafeInteger(data.lastSeq)) {
          throw new Error('Invalid match snapshot')
        }
        current = data
        setSnapshot(data)
        if (data.balls.length) setLastUpdatedAt(Date.now())
        connect()
      } catch {
        if (!cancelled) scheduleReconnect()
      }
    }
    start()

    return () => {
      cancelled = true
      controller.abort()
      document.removeEventListener('visibilitychange', updateView)
      notifyView.current = null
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
  }, [matchId, enabled, preview, manualTrigger])

  return {
    status,
    isLive: status === 'live',
    balls: snapshot?.balls ?? [],
    runNumber: snapshot?.runNumber ?? 0,
    lastSeq: snapshot?.lastSeq ?? 0,
    lastUpdatedAt,
    reconnectAttempt,
    lastProcessingMs,
    setCommentary,
    reconnectNow,
  }
}
