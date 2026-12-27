import { apiRequest } from './client'

/**
 * Start a first or second innings on a live limited-overs match (ADMIN only).
 * POST /api/admin/matches/{publicId}/innings
 */
export function startInnings(publicId, { battingTeamId, strikerId, nonStrikerId }) {
  return apiRequest(`/api/admin/matches/${encodeURIComponent(publicId)}/innings`, {
    method: 'POST',
    auth: true,
    body: {
      battingTeamId: Number(battingTeamId),
      strikerId: Number(strikerId),
      nonStrikerId: Number(nonStrikerId),
    },
  })
}

/**
 * Submit a manual ball delivery (ADMIN only).
 * POST /api/admin/matches/{publicId}/innings/{inningsId}/balls
 */
export function recordDelivery(publicId, inningsId, payload) {
  const body = {
    expectedSeq: Number(payload.expectedSeq),
    bowlerId: Number(payload.bowlerId),
    batRuns: Number(payload.batRuns || 0),
    wides: Number(payload.wides || 0),
    noBalls: Number(payload.noBalls || 0),
    byes: Number(payload.byes || 0),
    legByes: Number(payload.legByes || 0),
    penaltyRuns: Number(payload.penaltyRuns || 0),
  }
  if (payload.dismissedPlayerId != null && payload.dismissedPlayerId !== '') {
    body.dismissedPlayerId = Number(payload.dismissedPlayerId)
    body.wicketType = payload.wicketType
    if (payload.nextBatterId != null && payload.nextBatterId !== '') {
      body.nextBatterId = Number(payload.nextBatterId)
    }
  }
  return apiRequest(
    `/api/admin/matches/${encodeURIComponent(publicId)}/innings/${encodeURIComponent(inningsId)}/balls`,
    {
      method: 'POST',
      auth: true,
      body,
    }
  )
}
