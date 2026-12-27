/**
 * Client-side validation mirroring backend BallRequest.java and DeliveryRules.java.
 * Keeps manual scoring fast and prevents invalid requests before hitting the server.
 */

export const WICKET_TYPES = [
  'BOWLED',
  'CAUGHT',
  'LBW',
  'STUMPED',
  'HIT_WICKET',
  'RUN_OUT',
]

export function validateBallDraft(draft) {
  const errors = {}
  const expectedSeq = Number(draft.expectedSeq)
  const bowlerId = Number(draft.bowlerId)
  const batRuns = Number(draft.batRuns || 0)
  const wides = Number(draft.wides || 0)
  const noBalls = Number(draft.noBalls || 0)
  const byes = Number(draft.byes || 0)
  const legByes = Number(draft.legByes || 0)
  const penaltyRuns = Number(draft.penaltyRuns || 0)

  if (!Number.isInteger(expectedSeq) || expectedSeq < 0) {
    errors.expectedSeq = 'Expected sequence must be a non-negative integer.'
  }
  if (!Number.isInteger(bowlerId) || bowlerId <= 0) {
    errors.bowlerId = 'Select or enter a positive bowler player ID.'
  }

  for (const [key, val] of [
    ['batRuns', batRuns],
    ['wides', wides],
    ['byes', byes],
    ['legByes', legByes],
    ['penaltyRuns', penaltyRuns],
  ]) {
    if (!Number.isInteger(val) || val < 0 || val > 99) {
      errors[key] = 'Must be an integer between 0 and 99.'
    }
  }
  if (!Number.isInteger(noBalls) || noBalls < 0 || noBalls > 1) {
    errors.noBalls = 'No-ball must be 0 or 1.'
  }

  if (wides > 0 && (noBalls > 0 || batRuns > 0 || byes > 0 || legByes > 0)) {
    errors.scoring = 'A wide cannot be combined with no-ball, bat runs, byes, or leg byes.'
  } else if (batRuns > 0 && (byes > 0 || legByes > 0)) {
    errors.scoring = 'Bat runs cannot be combined with byes or leg byes.'
  } else if (byes > 0 && legByes > 0) {
    errors.scoring = 'Byes and leg byes cannot both be greater than 0.'
  }

  if (draft.isWicket) {
    const dismissedId = Number(draft.dismissedPlayerId)
    if (!Number.isInteger(dismissedId) || dismissedId <= 0) {
      errors.dismissedPlayerId = 'Choose the dismissed batter.'
    }
    if (!WICKET_TYPES.includes(draft.wicketType)) {
      errors.wicketType = 'Choose a valid wicket type.'
    }
    if (draft.wicketType !== 'RUN_OUT') {
      if (noBalls > 0) {
        errors.wicketType = 'Only RUN_OUT is valid on a no-ball.'
      } else if (wides > 0 && !['STUMPED', 'HIT_WICKET'].includes(draft.wicketType)) {
        errors.wicketType = 'On a wide, only STUMPED, HIT_WICKET, or RUN_OUT is valid.'
      }
    }
    if (draft.nextBatterId !== '' && draft.nextBatterId != null) {
      const nextId = Number(draft.nextBatterId)
      if (!Number.isInteger(nextId) || nextId <= 0) {
        errors.nextBatterId = 'Replacement batter ID must be positive.'
      }
    }
  }

  return {
    valid: Object.keys(errors).length === 0,
    errors,
  }
}

export function validateStartInningsDraft(draft) {
  const errors = {}
  const teamId = Number(draft.battingTeamId)
  const strikerId = Number(draft.strikerId)
  const nonStrikerId = Number(draft.nonStrikerId)

  if (!Number.isInteger(teamId) || teamId <= 0) {
    errors.battingTeamId = 'Select or enter a positive batting team ID.'
  }
  if (!Number.isInteger(strikerId) || strikerId <= 0) {
    errors.strikerId = 'Enter a positive striker player ID.'
  }
  if (!Number.isInteger(nonStrikerId) || nonStrikerId <= 0) {
    errors.nonStrikerId = 'Enter a positive non-striker player ID.'
  }
  if (strikerId > 0 && nonStrikerId > 0 && strikerId === nonStrikerId) {
    errors.nonStrikerId = 'Striker and non-striker must be different players.'
  }

  return {
    valid: Object.keys(errors).length === 0,
    errors,
  }
}

/**
 * Source-of-truth matrix of backend admin capabilities.
 */
export const ADMIN_CAPABILITY_MATRIX = [
  {
    feature: 'Admin login & profile',
    status: 'available',
    endpoint: 'POST /api/auth/login · GET /api/auth/me',
    note: 'JWT HS256 bearer auth (15 min lifetime, in-memory storage).',
  },
  {
    feature: 'System health check',
    status: 'available',
    endpoint: 'GET /api/health',
    note: 'Displays live backend availability.',
  },
  {
    feature: 'Start innings (manual)',
    status: 'available',
    endpoint: 'POST /api/admin/matches/{publicId}/innings',
    note: 'ADMIN role required. Opens 1st or 2nd innings with opening batters.',
  },
  {
    feature: 'Manual ball-by-ball scoring',
    status: 'available',
    endpoint: 'POST /api/admin/matches/{publicId}/innings/{inningsId}/balls',
    note: 'ADMIN role required. Optimistic lock via expectedSeq.',
  },
  {
    feature: 'Demo match simulation step',
    status: 'available',
    endpoint: 'POST /api/matches/{publicId}/simulate',
    note: 'ADMIN role required. Advances a demo match by one delivery.',
  },
  {
    feature: 'Monitor fan chat & leaderboard',
    status: 'readonly',
    endpoint: 'GET & WS /api/matches/{id}/chat · /leaderboard',
    note: 'Read-only monitoring. Admin cannot post or delete messages.',
  },
  {
    feature: 'Create / edit / delete matches',
    status: 'missing',
    endpoint: 'Not implemented',
    note: 'No POST/PUT/DELETE /api/admin/matches endpoints exist in backend.',
  },
  {
    feature: 'Manage teams & players',
    status: 'missing',
    endpoint: 'Not implemented',
    note: 'No /api/admin/teams or /api/admin/players endpoints exist.',
  },
  {
    feature: 'User management',
    status: 'missing',
    endpoint: 'Not implemented',
    note: 'No /api/admin/users list, role-change, or disable endpoints exist.',
  },
  {
    feature: 'Chat moderation actions',
    status: 'missing',
    endpoint: 'Not implemented',
    note: 'Automated moderation runs on POST /chat; no admin delete/ban endpoints exist.',
  },
  {
    feature: 'Change password / update profile',
    status: 'missing',
    endpoint: 'Not implemented',
    note: 'No /api/auth/password or profile mutation endpoint exists.',
  },
]
