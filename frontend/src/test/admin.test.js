import { describe, expect, it } from 'vitest'
import { validateBallDraft, validateStartInningsDraft } from '../utils/admin'

describe('admin manual scoring validation', () => {
  it('accepts valid legal deliveries and wickets', () => {
    expect(
      validateBallDraft({
        expectedSeq: 12,
        bowlerId: 9,
        batRuns: 4,
        wides: 0,
        noBalls: 0,
        byes: 0,
        legByes: 0,
        penaltyRuns: 0,
        isWicket: false,
      }).valid
    ).toBe(true)

    expect(
      validateBallDraft({
        expectedSeq: 13,
        bowlerId: 9,
        batRuns: 0,
        wides: 0,
        noBalls: 0,
        byes: 0,
        legByes: 0,
        penaltyRuns: 0,
        isWicket: true,
        dismissedPlayerId: 2,
        wicketType: 'BOWLED',
        nextBatterId: 3,
      }).valid
    ).toBe(true)
  })

  it('enforces backend mutual exclusion for wides, bat runs, byes, and leg byes', () => {
    expect(
      validateBallDraft({
        expectedSeq: 0,
        bowlerId: 9,
        batRuns: 1,
        wides: 1,
      }).valid
    ).toBe(false)

    expect(
      validateBallDraft({
        expectedSeq: 0,
        bowlerId: 9,
        batRuns: 2,
        byes: 1,
      }).valid
    ).toBe(false)

    expect(
      validateBallDraft({
        expectedSeq: 0,
        bowlerId: 9,
        byes: 1,
        legByes: 1,
      }).valid
    ).toBe(false)
  })

  it('enforces dismissal rules on no-balls and wides', () => {
    expect(
      validateBallDraft({
        expectedSeq: 1,
        bowlerId: 9,
        noBalls: 1,
        isWicket: true,
        dismissedPlayerId: 2,
        wicketType: 'BOWLED',
      }).valid
    ).toBe(false)

    expect(
      validateBallDraft({
        expectedSeq: 1,
        bowlerId: 9,
        noBalls: 1,
        isWicket: true,
        dismissedPlayerId: 2,
        wicketType: 'RUN_OUT',
      }).valid
    ).toBe(true)

    expect(
      validateBallDraft({
        expectedSeq: 1,
        bowlerId: 9,
        wides: 1,
        isWicket: true,
        dismissedPlayerId: 2,
        wicketType: 'STUMPED',
      }).valid
    ).toBe(true)

    expect(
      validateBallDraft({
        expectedSeq: 1,
        bowlerId: 9,
        wides: 1,
        isWicket: true,
        dismissedPlayerId: 2,
        wicketType: 'CAUGHT',
      }).valid
    ).toBe(false)
  })

  it('validates start innings openers are distinct positive IDs', () => {
    expect(validateStartInningsDraft({ battingTeamId: 1, strikerId: 1, nonStrikerId: 2 }).valid).toBe(true)
    expect(validateStartInningsDraft({ battingTeamId: 1, strikerId: 2, nonStrikerId: 2 }).valid).toBe(false)
    expect(validateStartInningsDraft({ battingTeamId: 0, strikerId: 1, nonStrikerId: 2 }).valid).toBe(false)
  })
})
