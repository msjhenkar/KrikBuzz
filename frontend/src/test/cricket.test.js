import { describe, expect, it } from 'vitest'
import {
  calculateRequiredRunRate,
  calculateRunRate,
  deriveLiveStateFromBalls,
  formatOvers,
  formatRate,
  getDeliveryDisplay,
  getDeliveryExtras,
  getDeliveryTotalRuns,
  isLegalDelivery,
  oversToLegalBalls,
  resolveTeamMeta,
} from '../utils/cricket'

describe('cricket overs and rate calculations', () => {
  it('formats legal balls using integer cricket notation, never decimal overs', () => {
    expect(formatOvers(0)).toBe('0.0')
    expect(formatOvers(1)).toBe('0.1')
    expect(formatOvers(5)).toBe('0.5')
    expect(formatOvers(6)).toBe('1.0')
    expect(formatOvers(7)).toBe('1.1')
    expect(formatOvers(120)).toBe('20.0')
  })

  it('parses overs notation strictly (ball count 0-5)', () => {
    expect(oversToLegalBalls('0.0')).toBe(0)
    expect(oversToLegalBalls('3.4')).toBe(22)
    expect(oversToLegalBalls('19.5')).toBe(119)
    expect(oversToLegalBalls(20)).toBe(120)
    expect(() => oversToLegalBalls('3.6')).toThrow()
    expect(() => oversToLegalBalls('3.9')).toThrow()
  })

  it('computes current run rate accurately from legal balls', () => {
    expect(calculateRunRate(0, 0)).toBeNull()
    expect(formatRate(calculateRunRate(36, 24))).toBe('9.00')
    expect(formatRate(calculateRunRate(10, 6))).toBe('10.00')
    expect(formatRate(calculateRunRate(45, 31))).toBe('8.71')
  })

  it('computes required run rate using remaining legal balls', () => {
    expect(calculateRequiredRunRate(181, 145, 96, 120)).toBeCloseTo(9.0, 4)
    expect(calculateRequiredRunRate(150, 150, 114, 120)).toBe(0)
    expect(calculateRequiredRunRate(150, 140, 120, 120)).toBeNull()
    expect(calculateRequiredRunRate(null, 50, 30, 120)).toBeNull()
  })

  it('handles legal vs illegal deliveries and extras totals', () => {
    const wide = { batRuns: 0, wides: 1, noBalls: 0, byes: 0, legByes: 0, penaltyRuns: 0, legal: false }
    const noBallFour = { batRuns: 4, wides: 0, noBalls: 1, byes: 0, legByes: 0, penaltyRuns: 0, legal: false }
    const dot = { batRuns: 0, wides: 0, noBalls: 0, byes: 0, legByes: 0, penaltyRuns: 0, legal: true }

    expect(isLegalDelivery(wide)).toBe(false)
    expect(getDeliveryExtras(wide)).toBe(1)
    expect(getDeliveryTotalRuns(wide)).toBe(1)
    expect(getDeliveryDisplay(wide)).toMatchObject({ label: 'Wd', variant: 'extra' })

    expect(isLegalDelivery(noBallFour)).toBe(false)
    expect(getDeliveryTotalRuns(noBallFour)).toBe(5)
    expect(getDeliveryDisplay(noBallFour)).toMatchObject({ label: '4+Nb', variant: 'four' })

    expect(isLegalDelivery(dot)).toBe(true)
    expect(getDeliveryDisplay(dot)).toMatchObject({ label: '0', variant: 'dot' })
  })

  it('classifies wickets accurately', () => {
    const wicket = {
      batRuns: 0,
      wides: 0,
      noBalls: 0,
      byes: 0,
      legByes: 0,
      penaltyRuns: 0,
      dismissedPlayerId: 12,
      wicketType: 'BOWLED',
      legal: true,
    }
    expect(getDeliveryDisplay(wicket)).toMatchObject({ label: 'W', variant: 'wicket' })
  })

  it('derives innings state and free-hit carryover from raw ball stream', () => {
    const balls = [
      { seq: 1, inningsId: 10, overNumber: 1, batRuns: 4, wides: 0, noBalls: 0, byes: 0, legByes: 0, penaltyRuns: 0, legal: true, scoreAfter: 4, wicketsAfter: 0, legalBallsAfter: 1 },
      { seq: 2, inningsId: 10, overNumber: 1, batRuns: 0, wides: 0, noBalls: 1, byes: 0, legByes: 0, penaltyRuns: 0, legal: false, scoreAfter: 5, wicketsAfter: 0, legalBallsAfter: 1 },
      { seq: 3, inningsId: 10, overNumber: 1, batRuns: 0, wides: 1, noBalls: 0, byes: 0, legByes: 0, penaltyRuns: 0, legal: false, scoreAfter: 6, wicketsAfter: 0, legalBallsAfter: 1 },
    ]
    const state = deriveLiveStateFromBalls(balls, { oversPerInnings: 20, matchPublicId: 'demo' })
    expect(state.lastSeq).toBe(3)
    expect(state.currentInnings.runs).toBe(6)
    expect(state.currentInnings.overs).toBe('0.1')
    expect(state.currentInnings.freeHit).toBe(true)
  })
})

it('uses the live fixture and tracks an away side batting first across the chase', () => {
  const match = { publicId: 'demo', homeTeamId: 3, awayTeamId: 4,
    homeName: 'England', homeCode: 'ENG', awayName: 'New Zealand', awayCode: 'NZ' }
  expect(resolveTeamMeta(match, false)).toEqual({ id: 4, name: 'New Zealand', shortName: 'NZ' })
  const score = deriveLiveStateFromBalls([
    { seq: 1, inningsId: 80, inningsNumber: 1, battingTeamId: 4, scoreAfter: 155 },
    { seq: 2, inningsId: 81, inningsNumber: 2, battingTeamId: 3, scoreAfter: 2 },
  ])
  expect(score.previousInnings.battingTeamId).toBe(4)
  expect(score.currentInnings.battingTeamId).toBe(3)
  expect(score.currentInnings.target).toBe(156)
})
