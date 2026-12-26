import { describe, expect, it } from 'vitest'
import {
  computeBackoffDelay,
  detectRunRestart,
  mergeChatMessages,
  mergeDeliveries,
} from '../utils/wsRecovery'

describe('WebSocket recovery and deduplication helpers', () => {
  it('computes capped exponential backoff delays', () => {
    expect(computeBackoffDelay(0, { baseMs: 500, maxMs: 15000 })).toBe(500)
    expect(computeBackoffDelay(1, { baseMs: 500, maxMs: 15000 })).toBe(1000)
    expect(computeBackoffDelay(2, { baseMs: 500, maxMs: 15000 })).toBe(2000)
    expect(computeBackoffDelay(10, { baseMs: 500, maxMs: 15000 })).toBe(15000)
  })

  it('deduplicates deliveries and preserves ascending seq order', () => {
    const existing = [
      { seq: 1, batRuns: 0 },
      { seq: 2, batRuns: 4 },
    ]
    const merged = mergeDeliveries(existing, [
      { seq: 2, batRuns: 4 },
      { seq: 3, batRuns: 1 },
    ])
    expect(merged.balls.map((b) => b.seq)).toEqual([1, 2, 3])
    expect(merged.added).toBe(1)
    expect(merged.lastSeq).toBe(3)
    expect(merged.hasGap).toBe(false)
  })

  it('detects sequence gaps for REST replay recovery', () => {
    const existing = [
      { seq: 10 },
      { seq: 11 },
    ]
    const merged = mergeDeliveries(existing, [{ seq: 14 }])
    expect(merged.hasGap).toBe(true)
    expect(merged.gapFrom).toBe(11)
    expect(merged.lastSeq).toBe(14)
  })

  it('detects demo match restarts via runId change or seq reset', () => {
    expect(detectRunRestart({ previousRunId: 1, nextRunId: 2, previousSeq: 120, nextSeq: 121 })).toEqual({
      restarted: true,
      reason: 'run_id_changed',
    })
    expect(detectRunRestart({ previousRunId: 2, nextRunId: 2, previousSeq: 50, nextSeq: 1 })).toEqual({
      restarted: true,
      reason: 'sequence_reset',
    })
    expect(detectRunRestart({ previousRunId: 2, nextRunId: 2, previousSeq: 50, nextSeq: 51 })).toEqual({
      restarted: false,
      reason: null,
    })
  })

  it('deduplicates and caps chat messages in ascending ID order', () => {
    const existing = [
      { id: 1, text: 'hello' },
      { id: 2, text: 'four!' },
    ]
    const merged = mergeChatMessages(
      existing,
      [
        { id: 2, text: 'four!' },
        { id: 3, text: 'what a shot' },
        { id: 4, text: 'go IND' },
      ],
      3
    )
    expect(merged.messages.map((m) => m.id)).toEqual([2, 3, 4])
    expect(merged.lastId).toBe(4)
  })
})
