import { describe, expect, it } from 'vitest'
import {
  calculatePredictionPoints,
  classifyPredictionError,
  evaluatePredictionEligibility,
  getBucketForRuns,
} from '../utils/predictions'

it('blocks picks until lookup succeeds and locks only the saved over', () => {
  const state = { board: { runId: 7, next: { innings: 1, over: 2 } }, user: { role: 'FAN' }, isConnected: true }
  expect(evaluatePredictionEligibility({ ...state, checkingPick: true }).canSubmit).toBe(false)
  expect(evaluatePredictionEligibility({ ...state, pickError: true }).canSubmit).toBe(false)
  const pick = { runId: 7, innings: 1, over: 2, bucket: '6-10' }
  expect(evaluatePredictionEligibility({ ...state, pick }).reason).toContain('6-10')
  expect(evaluatePredictionEligibility({ ...state, pick: { ...pick, over: 1 } }).canSubmit).toBe(true)
})

describe('prediction scoring and eligibility rules', () => {
  it('maps over run totals to the correct bucket', () => {
    expect(getBucketForRuns(0)).toBe('0-5')
    expect(getBucketForRuns(5)).toBe('0-5')
    expect(getBucketForRuns(6)).toBe('6-10')
    expect(getBucketForRuns(10)).toBe('6-10')
    expect(getBucketForRuns(11)).toBe('11+')
    expect(getBucketForRuns(24)).toBe('11+')
  })

  it('matches the PREDICTIONS.md scoring matrix', () => {
    expect(calculatePredictionPoints('0-5', '0-5')).toBe(10)
    expect(calculatePredictionPoints('0-5', '6-10')).toBe(3)
    expect(calculatePredictionPoints('0-5', '11+')).toBe(0)
    expect(calculatePredictionPoints('6-10', '0-5')).toBe(3)
    expect(calculatePredictionPoints('6-10', '6-10')).toBe(10)
    expect(calculatePredictionPoints('6-10', '11+')).toBe(3)
    expect(calculatePredictionPoints('11+', '0-5')).toBe(0)
    expect(calculatePredictionPoints('11+', '6-10')).toBe(3)
    expect(calculatePredictionPoints('11+', '11+')).toBe(10)
  })

  it('enforces auth, FAN role, closed window, connection, and duplicate lock', () => {
    const board = { runId: 5, next: { innings: 1, over: 4 }, leaderboard: [] }
    const fan = { id: 42, role: 'FAN' }
    const admin = { id: 1, role: 'ADMIN' }

    expect(
      evaluatePredictionEligibility({ board, user: fan, pick: null, isConnected: true, isSubmitting: false }).state
    ).toBe('open')

    expect(
      evaluatePredictionEligibility({ board, user: null, pick: null, isConnected: true, isSubmitting: false }).state
    ).toBe('guest')

    expect(
      evaluatePredictionEligibility({ board, user: admin, pick: null, isConnected: true, isSubmitting: false }).state
    ).toBe('forbidden_role')

    expect(
      evaluatePredictionEligibility({ board: { runId: 5, next: null }, user: fan, pick: null, isConnected: true, isSubmitting: false }).state
    ).toBe('closed')

    expect(
      evaluatePredictionEligibility({ board, user: fan, pick: null, isConnected: false, isSubmitting: false }).state
    ).toBe('disconnected')

    expect(
      evaluatePredictionEligibility({
        board,
        user: fan,
        pick: { runId: 5, innings: 1, over: 4, bucket: '6-10' },
        isConnected: true,
        isSubmitting: false,
      }).state
    ).toBe('locked')

    // Previous run pick must NOT lock new run over
    expect(
      evaluatePredictionEligibility({
        board,
        user: fan,
        pick: { runId: 4, innings: 1, over: 4, bucket: '6-10' },
        isConnected: true,
        isSubmitting: false,
      }).state
    ).toBe('open')
  })

  it('classifies HTTP 409, 401, and 403 prediction errors cleanly', () => {
    expect(classifyPredictionError({ status: 409, message: 'Already predicted this over' }).kind).toBe('duplicate')
    expect(classifyPredictionError({ status: 409, message: 'Predict the next unstarted over only' }).kind).toBe('stale_or_closed')
    expect(classifyPredictionError({ status: 401 }).kind).toBe('expired_session')
    expect(classifyPredictionError({ status: 403 }).kind).toBe('forbidden_role')
  })
})
