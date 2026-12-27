import { appendLiveDelivery } from '../utils/wsRecovery'
import { fetchRunDeliveries } from '../api/matches'
import { expect, it, vi } from 'vitest'
import { selectLiveScore } from '../utils/cricket'

it('shows the same delivery to guests and fans while score requests catch up', () => {
  const stream = { lastSeq: 9274, currentInnings: { runs: 70, wickets: 2 } }
  expect(selectLiveScore(stream, null)).toBe(stream)
  for (const lastSeq of [9273, 9274]) {
    expect(selectLiveScore(stream, { lastSeq, innings: [{ runs: 66 }] })).toBe(stream)
  }
})

it('uses a newer snapshot without mixing innings from an earlier match', () => {
  const stream = { lastSeq: 9274, previousInnings: { runs: 150 } }
  expect(selectLiveScore(stream, { lastSeq: 9275, innings: [{ runs: 1 }] })).toEqual({
    currentInnings: { runs: 1 }, previousInnings: null, lastSeq: 9275,
  })
})

it('keeps both innings and drops the previous run on rollover', () => {
  const first = { seq: 9200, runId: 40, runNumber: 40, inningsNumber: 1 }
  const start = { runId: 40, lastSeq: 9200, balls: [first] }
  const chase = appendLiveDelivery(start, { ...first, seq: 9201, inningsNumber: 2 })
  expect(chase.balls).toHaveLength(2)
  expect(appendLiveDelivery(chase, first)).toBe(chase)
  const next = { ...first, seq: 9202, runId: 41, runNumber: 41 }
  expect(appendLiveDelivery(chase, next).balls).toEqual([next])
  expect(appendLiveDelivery(start, next)).toBeNull()
})

it('loads one run on startup and requests earlier runs explicitly', async () => {
  const fetch = vi.fn().mockResolvedValue({ status: 204 })
  vi.stubGlobal('fetch', fetch)
  try {
    await fetchRunDeliveries('demo')
    await fetchRunDeliveries('demo', { beforeRun: 41 })
    expect(fetch.mock.calls.map(([url]) => url)).toEqual([
      '/api/matches/demo/deliveries', '/api/matches/demo/deliveries?beforeRun=41',
    ])
  } finally {
    vi.unstubAllGlobals()
  }
})
