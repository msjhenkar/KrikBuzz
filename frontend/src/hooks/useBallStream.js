import { useCallback, useEffect, useRef, useState } from 'react'
import { fetchBallsSince } from '../api/matches'
import {
  buildWsUrl,
  computeBackoffDelay,
  detectRunRestart,
  mergeDeliveries,
} from '../utils/wsRecovery'

const WS_BASE = import.meta.env.VITE_WS_BASE_URL || ''

/**
 * Connects to the backend native WebSocket ball stream:
 *   /ws?matchId={publicId}&since={lastSeq}
 *
 * Handles:
 * - Immediate processing of live ball frames
 * - Micro-batched flushing during large initial replay bursts
 * - Deduplication by monotonic `seq`
 * - Gap recovery via REST GET /api/matches/{publicId}/balls?since={gapFrom}
 * - Exponential backoff reconnection with clean unmount/match-switch teardown
 * - Sequence reset / demo restart handling
 */
export function useBallStream(matchId, { enabled = true, onNewBall } = {}) {
  const [status, setStatus] = useState(enabled && matchId ? 'connecting' : 'disconnected')
  const [balls, setBalls] = useState([])
  const [lastSeq, setLastSeq] = useState(0)
  const [lastUpdatedAt, setLastUpdatedAt] = useState(null)
  const [reconnectAttempt, setReconnectAttempt] = useState(0)
  const [lastProcessingMs, setLastProcessingMs] = useState(null)
  const [manualTrigger, setManualTrigger] = useState(0)

  const ballsRef = useRef([])
  const lastSeqRef = useRef(0)
  const pendingRef = useRef([])
  const flushTimerRef = useRef(null)
  const recoveringRef = useRef(false)
  const onNewBallRef = useRef(onNewBall)
  onNewBallRef.current = onNewBall

  const resetStreamState = useCallback(() => {
    ballsRef.current = []
    lastSeqRef.current = 0
    pendingRef.current = []
    recoveringRef.current = false
    if (flushTimerRef.current) {
      clearTimeout(flushTimerRef.current)
      flushTimerRef.current = null
    }
    setBalls([])
    setLastSeq(0)
    setLastUpdatedAt(null)
    setLastProcessingMs(null)
  }, [])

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

    // Reset state whenever matchId changes
    resetStreamState()

    const flushPending = (isLiveBurst = false) => {
      if (cancelled || pendingRef.current.length === 0) return
      const startPerf = performance.now()
      const batch = pendingRef.current
      pendingRef.current = []

      // Check for sequence reset (e.g. DB re-seeded)
      const firstIncomingSeq = batch[0]?.seq ?? 0
      const restartCheck = detectRunRestart({
        previousSeq: lastSeqRef.current,
        nextSeq: firstIncomingSeq,
      })
      const base =
        restartCheck.restarted && batch.length > 0 && !ballsRef.current.some((b) => b.seq === firstIncomingSeq)
          ? []
          : ballsRef.current

      const merged = mergeDeliveries(base, batch)
      if (merged.added > 0 || base.length === 0) {
        ballsRef.current = merged.balls
        lastSeqRef.current = merged.lastSeq
        setBalls(merged.balls)
        setLastSeq(merged.lastSeq)
        setLastUpdatedAt(Date.now())
        setLastProcessingMs(Number((performance.now() - startPerf).toFixed(2)))
        if (onNewBallRef.current && isLiveBurst) {
          onNewBallRef.current(merged.balls[merged.balls.length - 1], merged.lastSeq)
        }
      }

      // Gap recovery via REST if we ever skipped a sequence number
      if (merged.hasGap && merged.gapFrom != null && !recoveringRef.current) {
        recoveringRef.current = true
        fetchBallsSince(matchId, merged.gapFrom)
          .then((res) => {
            if (cancelled) return
            const recovered = Array.isArray(res?.balls) ? res.balls : []
            if (recovered.length > 0) {
              const patched = mergeDeliveries(ballsRef.current, recovered)
              ballsRef.current = patched.balls
              lastSeqRef.current = patched.lastSeq
              setBalls(patched.balls)
              setLastSeq(patched.lastSeq)
              setLastUpdatedAt(Date.now())
            }
          })
          .catch(() => {
            // Reconnect / next frame will retry cleanly
          })
          .finally(() => {
            recoveringRef.current = false
          })
      }
    }

    const connect = () => {
      if (cancelled) return
      setStatus(attempt === 0 ? 'connecting' : 'reconnecting')
      const cursor = lastSeqRef.current
      const wsPath = `/ws?matchId=${encodeURIComponent(matchId)}&since=${cursor}`
      const url = buildWsUrl(wsPath, WS_BASE)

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
        let payload
        try {
          payload = JSON.parse(event.data)
        } catch {
          return
        }
        if (payload?.type !== 'ball' || typeof payload.seq !== 'number') return

        pendingRef.current.push(payload)

        // If we are already caught up (single live ball), flush immediately for <1s latency.
        // During high-speed initial replay bursts, batch briefly to avoid excessive re-renders.
        if (pendingRef.current.length === 1 && !flushTimerRef.current) {
          if (lastSeqRef.current > 0) {
            flushPending(true)
          } else {
            flushTimerRef.current = setTimeout(() => {
              flushTimerRef.current = null
              flushPending(false)
            }, 35)
          }
        } else if (pendingRef.current.length >= 100) {
          if (flushTimerRef.current) {
            clearTimeout(flushTimerRef.current)
            flushTimerRef.current = null
          }
          flushPending(false)
        }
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
      reconnectTimer = setTimeout(connect, delay)
    }

    connect()

    return () => {
      cancelled = true
      if (reconnectTimer) clearTimeout(reconnectTimer)
      if (flushTimerRef.current) {
        clearTimeout(flushTimerRef.current)
        flushTimerRef.current = null
      }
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
  }, [matchId, enabled, manualTrigger, resetStreamState])

  return {
    status,
    isLive: status === 'live',
    balls,
    lastSeq,
    lastUpdatedAt,
    reconnectAttempt,
    lastProcessingMs,
    reconnectNow,
  }
}
