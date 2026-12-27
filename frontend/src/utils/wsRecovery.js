/**
 * Pure WebSocket recovery, sequence deduplication, and backoff utilities.
 * Keeps real-time stream handling deterministic and easily unit-testable.
 */

export function computeBackoffDelay(attempt, { baseMs = 500, maxMs = 15000 } = {}) {
  const safeAttempt = Math.max(0, Math.floor(Number(attempt) || 0))
  return Math.min(maxMs, baseMs * 2 ** safeAttempt)
}

/**
 * Merge incoming deliveries into an ordered, deduplicated array keyed by monotonic `seq`.
 * Returns the merged array plus metadata about whether new items were added or gaps detected.
 */
export function mergeDeliveries(existing, incoming) {
  const incomingList = Array.isArray(incoming) ? incoming : [incoming]
  if (incomingList.length === 0) {
    const lastSeq = existing.length ? existing[existing.length - 1].seq : 0
    return { balls: existing, added: 0, lastSeq, hasGap: false, gapFrom: null }
  }

  const map = new Map()
  let maxExistingSeq = 0
  for (const ball of existing) {
    if (ball && typeof ball.seq === 'number') {
      map.set(ball.seq, ball)
      if (ball.seq > maxExistingSeq) maxExistingSeq = ball.seq
    }
  }

  let added = 0
  let firstNewSeq = null
  for (const ball of incomingList) {
    if (!ball || typeof ball.seq !== 'number') continue
    if (!map.has(ball.seq)) {
      map.set(ball.seq, ball)
      added += 1
      if (firstNewSeq === null || ball.seq < firstNewSeq) {
        firstNewSeq = ball.seq
      }
    }
  }

  if (added === 0) {
    return { balls: existing, added: 0, lastSeq: maxExistingSeq, hasGap: false, gapFrom: null }
  }

  const sorted = [...map.values()].sort((a, b) => a.seq - b.seq)
  const lastSeq = sorted.length ? sorted[sorted.length - 1].seq : 0
  const hasGap = maxExistingSeq > 0 && firstNewSeq !== null && firstNewSeq > maxExistingSeq + 1

  return {
    balls: sorted,
    added,
    lastSeq,
    hasGap,
    gapFrom: hasGap ? maxExistingSeq : null,
  }
}

/**
 * Merge incoming chat messages ordered and deduplicated by ascending message `id`.
 */
export function mergeChatMessages(existing, incoming, maxMessages = 150) {
  const incomingList = Array.isArray(incoming) ? incoming : [incoming]
  if (incomingList.length === 0) {
    const lastId = existing.length ? existing[existing.length - 1].id : 0
    return { messages: existing, added: 0, lastId }
  }

  const seen = new Map()
  for (const msg of existing) {
    if (msg && typeof msg.id === 'number') seen.set(msg.id, msg)
  }

  let added = 0
  for (const msg of incomingList) {
    if (!msg || typeof msg.id !== 'number') continue
    if (!seen.has(msg.id)) {
      seen.set(msg.id, msg)
      added += 1
    }
  }

  if (added === 0) {
    const lastId = existing.length ? existing[existing.length - 1].id : 0
    return { messages: existing, added: 0, lastId }
  }

  let sorted = [...seen.values()].sort((a, b) => a.id - b.id)
  if (sorted.length > maxMessages) {
    sorted = sorted.slice(sorted.length - maxMessages)
  }
  return {
    messages: sorted,
    added,
    lastId: sorted.length ? sorted[sorted.length - 1].id : 0,
  }
}

/**
 * Detect whether a sequence cursor reset occurred (e.g. database re-seeded or new match run).
 */
export function detectRunRestart({ previousRunId, nextRunId, previousSeq, nextSeq }) {
  if (previousRunId != null && nextRunId != null && nextRunId !== previousRunId) {
    return { restarted: true, reason: 'run_id_changed' }
  }
  if (previousSeq > 0 && nextSeq > 0 && nextSeq < previousSeq) {
    return { restarted: true, reason: 'sequence_reset' }
  }
  return { restarted: false, reason: null }
}

/**
 * Build a WebSocket URL relative to current window location or configured VITE_WS_BASE_URL.
 */
export function buildWsUrl(pathWithQuery, overrideBase = '') {
  if (overrideBase) {
    const normalized = overrideBase.replace(/\/+$/, '')
    return `${normalized}${pathWithQuery}`
  }
  const url = new URL(pathWithQuery, window.location.href)
  url.protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
  return url.toString()
}

// Ignore duplicate frames. A new run continues the cursor but starts a clean feed.
export function appendLiveDelivery(current, ball) {
  if (ball.seq <= current.lastSeq) return current
  if (ball.seq !== current.lastSeq + 1) return null
  return {
    runId: ball.runId,
    runNumber: ball.runNumber,
    lastSeq: ball.seq,
    balls: ball.runId === current.runId ? [...current.balls, ball] : [ball],
  }
}
