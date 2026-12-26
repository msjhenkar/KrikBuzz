import { useCallback, useEffect, useRef, useState } from 'react'
import { buildWsUrl, computeBackoffDelay, mergeChatMessages } from '../utils/wsRecovery'

const WS_BASE = import.meta.env.VITE_WS_BASE_URL || ''

/**
 * Connects to the backend native WebSocket chat stream:
 *   /ws?matchId={publicId}&chat=true[&since={lastId}]
 *
 * Only approved messages arrive from the server in commit order.
 */
export function useChatStream(matchId, { enabled = true } = {}) {
  const [status, setStatus] = useState(enabled && matchId ? 'connecting' : 'disconnected')
  const [messages, setMessages] = useState([])
  const [reconnectAttempt, setReconnectAttempt] = useState(0)
  const [manualTrigger, setManualTrigger] = useState(0)

  const messagesRef = useRef([])
  const lastIdRef = useRef(0)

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

    messagesRef.current = []
    lastIdRef.current = 0
    setMessages([])

    const connect = () => {
      if (cancelled) return
      setStatus(attempt === 0 ? 'connecting' : 'reconnecting')
      const params = new URLSearchParams({ matchId, chat: 'true' })
      if (lastIdRef.current > 0) params.set('since', String(lastIdRef.current))
      const url = buildWsUrl(`/ws?${params.toString()}`, WS_BASE)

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
        let msg
        try {
          msg = JSON.parse(event.data)
        } catch {
          return
        }
        if (msg?.type !== 'chat' || msg.matchId !== matchId) return
        const merged = mergeChatMessages(messagesRef.current, msg, 150)
        if (merged.added > 0) {
          messagesRef.current = merged.messages
          lastIdRef.current = merged.lastId
          setMessages(merged.messages)
        }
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
      const delay = computeBackoffDelay(attempt - 1, { baseMs: 800, maxMs: 15000 })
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
    messages,
    reconnectAttempt,
    reconnectNow,
  }
}
