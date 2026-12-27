/**
 * Cricket scoring and formatting utilities.
 * Overs are ALWAYS represented and calculated from integer legal ball counts.
 * Never perform floating-point decimal arithmetic on over strings like "3.4".
 */

export const BALLS_PER_OVER = 6

export function formatOvers(legalBalls) {
  const safe = Math.max(0, Math.floor(Number(legalBalls) || 0))
  const completed = Math.floor(safe / BALLS_PER_OVER)
  const remainder = safe % BALLS_PER_OVER
  return `${completed}.${remainder}`
}

export function oversToLegalBalls(overs) {
  if (typeof overs === 'number' && Number.isInteger(overs) && overs >= 0) {
    return overs * BALLS_PER_OVER
  }
  const str = String(overs ?? '').trim()
  const match = /^(\d+)(?:\.([0-5]))?$/.exec(str)
  if (!match) {
    throw new Error(`Invalid overs notation: "${overs}". Ball count must be 0–5.`)
  }
  const completed = Number(match[1])
  const balls = match[2] ? Number(match[2]) : 0
  return completed * BALLS_PER_OVER + balls
}

export function formatBallsRemaining(ballLimit, legalBalls) {
  if (!ballLimit || ballLimit <= 0) return null
  return Math.max(0, ballLimit - Math.max(0, legalBalls || 0))
}

export function calculateRunRate(runs, legalBalls) {
  const balls = Number(legalBalls) || 0
  if (balls <= 0) return null
  return ((Number(runs) || 0) * BALLS_PER_OVER) / balls
}

export function calculateRequiredRunRate(target, currentRuns, legalBalls, ballLimit) {
  if (target == null || ballLimit == null || ballLimit <= 0) return null
  const runsNeeded = target - (Number(currentRuns) || 0)
  if (runsNeeded <= 0) return 0
  const ballsLeft = ballLimit - (Number(legalBalls) || 0)
  if (ballsLeft <= 0) return null
  return (runsNeeded * BALLS_PER_OVER) / ballsLeft
}

export function formatRate(rate) {
  if (rate == null || !Number.isFinite(rate)) return '—'
  return rate.toFixed(2)
}

export function isLegalDelivery(ball) {
  if (!ball) return false
  if (typeof ball.legal === 'boolean') return ball.legal
  return (ball.wides || 0) === 0 && (ball.noBalls || 0) === 0
}

export function getDeliveryExtras(ball) {
  if (!ball) return 0
  return (
    (ball.wides || 0) +
    (ball.noBalls || 0) +
    (ball.byes || 0) +
    (ball.legByes || 0) +
    (ball.penaltyRuns || 0)
  )
}

export function getDeliveryTotalRuns(ball) {
  if (!ball) return 0
  return (ball.batRuns || 0) + getDeliveryExtras(ball)
}

/**
 * Classify a delivery for color-coded UI badges.
 * Variants: 'wicket' | 'six' | 'four' | 'extra' | 'run' | 'dot'
 */
export function getDeliveryDisplay(ball) {
  if (!ball) return { label: '—', variant: 'dot', description: 'No delivery' }

  const bat = ball.batRuns || 0
  const wides = ball.wides || 0
  const noBalls = ball.noBalls || 0
  const byes = ball.byes || 0
  const legByes = ball.legByes || 0
  const penalties = ball.penaltyRuns || 0
  const total = getDeliveryTotalRuns(ball)
  const isWicket = ball.dismissedPlayerId != null || Boolean(ball.wicketType)

  if (isWicket) {
    const suffix = wides > 0 ? 'Wd' : noBalls > 0 ? 'Nb' : ''
    return {
      label: suffix ? `W+${suffix}` : 'W',
      variant: 'wicket',
      description: formatWicketType(ball.wicketType) || 'Wicket',
    }
  }

  if (wides > 0) {
    return {
      label: wides === 1 ? 'Wd' : `${wides}Wd`,
      variant: 'extra',
      description: `${wides} wide${wides > 1 ? 's' : ''}`,
    }
  }

  if (noBalls > 0) {
    const other = bat + byes + legByes + penalties
    return {
      label: other > 0 ? `${other}+Nb` : 'Nb',
      variant: bat === 6 ? 'six' : bat === 4 ? 'four' : 'extra',
      description: `No ball${other > 0 ? ` + ${other}` : ''} (${total} total)`,
    }
  }

  if (bat === 6) {
    return { label: '6', variant: 'six', description: 'Six runs' }
  }

  if (bat === 4) {
    return { label: '4', variant: 'four', description: 'Boundary four' }
  }

  if (byes > 0) {
    return {
      label: `${byes}B`,
      variant: 'extra',
      description: `${byes} bye${byes > 1 ? 's' : ''}`,
    }
  }

  if (legByes > 0) {
    return {
      label: `${legByes}Lb`,
      variant: 'extra',
      description: `${legByes} leg bye${legByes > 1 ? 's' : ''}`,
    }
  }

  if (penalties > 0) {
    return {
      label: `${penalties}P`,
      variant: 'extra',
      description: `${penalties} penalty run${penalties > 1 ? 's' : ''}`,
    }
  }

  if (total === 0) {
    return { label: '0', variant: 'dot', description: 'Dot ball' }
  }

  return {
    label: String(bat),
    variant: 'run',
    description: `${bat} run${bat > 1 ? 's' : ''}`,
  }
}

export function formatWicketType(type) {
  if (!type) return ''
  return String(type)
    .toLowerCase()
    .split('_')
    .map((part) => (part ? part[0].toUpperCase() + part.slice(1) : ''))
    .join(' ')
}

export function formatOverBallPosition(ball) {
  if (!ball) return '—'
  const overBase = Math.max(0, (ball.overNumber || 1) - 1)
  if (!isLegalDelivery(ball)) {
    const ballsInOver = (ball.legalBallsAfter || 0) % BALLS_PER_OVER
    return `${overBase}.${ballsInOver}*`
  }
  const legalInOver = (ball.legalBallsAfter || 0) % BALLS_PER_OVER
  if (legalInOver === 0 && (ball.legalBallsAfter || 0) > 0) {
    return `${ball.overNumber}.0`
  }
  return `${overBase}.${legalInOver}`
}

/**
 * Group deliveries into over buckets in descending over order (newest over first).
 */
export function groupDeliveriesByOver(balls) {
  if (!Array.isArray(balls) || balls.length === 0) return []
  const map = new Map()
  for (const ball of balls) {
    const key = `${ball.inningsId}-${ball.overNumber}`
    if (!map.has(key)) {
      map.set(key, {
        key,
        inningsId: ball.inningsId,
        overNumber: ball.overNumber,
        balls: [],
        runs: 0,
        extras: 0,
        wickets: 0,
        legalBalls: 0,
      })
    }
    const group = map.get(key)
    group.balls.push(ball)
    group.runs += getDeliveryTotalRuns(ball)
    group.extras += getDeliveryExtras(ball)
    if (ball.dismissedPlayerId != null || ball.wicketType) group.wickets += 1
    if (isLegalDelivery(ball)) group.legalBalls += 1
  }
  return [...map.values()].sort((a, b) => {
    if (b.inningsId !== a.inningsId) return b.inningsId - a.inningsId
    return b.overNumber - a.overNumber
  })
}

/**
 * Clean fallback team labels derived ONLY from real backend context.
 * The seeded `demo` match uses India (IND) vs Australia (AUS) from V6__seed_demo_match.sql.
 * For any other match without scorecard names loaded, clean neutral ID-based abbreviations are returned.
 */
export function resolveTeamMeta(matchPublicId, teamId, isHome, scorecardInnings = []) {
  if (scorecardInnings?.length) {
    for (const card of scorecardInnings) {
      if (card.battingTeamId === teamId && card.battingTeam) {
        return { id: teamId, name: card.battingTeam, shortName: abbreviateTeam(card.battingTeam) }
      }
      if (card.battingTeamId !== teamId && card.bowlingTeam) {
        return { id: teamId, name: card.bowlingTeam, shortName: abbreviateTeam(card.bowlingTeam) }
      }
    }
  }
  if (matchPublicId === 'demo') {
    return isHome
      ? { id: teamId, name: 'India', shortName: 'IND' }
      : { id: teamId, name: 'Australia', shortName: 'AUS' }
  }
  const label = isHome ? 'Home XI' : 'Away XI'
  return { id: teamId, name: teamId ? `Team ${teamId}` : label, shortName: teamId ? `T${teamId}` : isHome ? 'HOM' : 'AWY' }
}

export function abbreviateTeam(name) {
  if (!name) return 'TM'
  const cleaned = String(name).trim()
  const words = cleaned.split(/\s+/).filter(Boolean)
  if (words.length === 1) return words[0].slice(0, 3).toUpperCase()
  return words.slice(0, 3).map((w) => w[0]).join('').toUpperCase()
}

/**
 * Derive a live innings snapshot purely from the public ball stream.
 * This ensures guests still see accurate live runs/wickets/overs/CRR/RRR even
 * when GET /api/matches/{publicId}/score requires authentication.
 */
export function deriveLiveStateFromBalls(balls, { oversPerInnings = 20, matchPublicId = '' } = {}) {
  if (!Array.isArray(balls) || balls.length === 0) {
    return {
      lastSeq: 0,
      innings: [],
      currentInnings: null,
      previousInnings: null,
      freeHit: false,
      runIndex: 1,
    }
  }

  // Group deliveries by inningsId in order of appearance (seq order)
  const orderedIds = []
  const byInnings = new Map()
  for (const ball of balls) {
    if (!byInnings.has(ball.inningsId)) {
      orderedIds.push(ball.inningsId)
      byInnings.set(ball.inningsId, [])
    }
    byInnings.get(ball.inningsId).push(ball)
  }

  const ballLimit = oversPerInnings ? oversPerInnings * BALLS_PER_OVER : null
  // Demo loops create new inningsId pairs continuously (1,2 | 3,4 | ...).
  // Pair the latest run cleanly by checking whether the latest innings is chasing or fresh.
  const latestId = orderedIds[orderedIds.length - 1]
  const prevId = orderedIds.length >= 2 ? orderedIds[orderedIds.length - 2] : null

  const summarize = (id, inningsNumber, target = null, status = 'live') => {
    const list = byInnings.get(id) || []
    const last = list[list.length - 1]
    if (!last) return null
    const legalBalls = last.legalBallsAfter || 0
    const isOverFinished = Boolean(
      (ballLimit && legalBalls >= ballLimit) || (last.wicketsAfter || 0) >= 10
    )
    const effectiveStatus = status === 'completed' || isOverFinished ? 'completed' : 'live'
    return {
      inningsId: id,
      inningsNumber,
      battingTeamId: null,
      status: effectiveStatus,
      target,
      runs: last.scoreAfter || 0,
      wickets: last.wicketsAfter || 0,
      legalBalls,
      overs: formatOvers(legalBalls),
      ballLimit,
      freeHit: Boolean((last.noBalls || 0) > 0),
      lastBall: last,
      deliveries: list,
    }
  }

  // Determine whether the latest innings is innings 2 of the current run.
  // In the demo simulator, innings 2 follows innings 1 directly with a completed innings 1.
  let previousInnings = null
  let currentInnings = null

  if (prevId != null && (balls.at(-1).inningsNumber ?? (orderedIds.length % 2 || 2)) === 2) {
    previousInnings = summarize(prevId, 1, null, 'completed')
    const target = previousInnings ? previousInnings.runs + 1 : null
    currentInnings = summarize(latestId, 2, target, 'live')
  } else {
    currentInnings = summarize(latestId, 1, null, 'live')
  }

  const lastBall = balls[balls.length - 1]
  // Check free-hit carryover through wides
  let freeHit = false
  if (currentInnings?.deliveries?.length) {
    for (const d of currentInnings.deliveries) {
      if ((d.noBalls || 0) > 0) freeHit = true
      else if (freeHit && (d.wides || 0) > 0) freeHit = true
      else freeHit = false
    }
  }
  if (currentInnings) currentInnings.freeHit = freeHit

  return {
    publicId: matchPublicId,
    lastSeq: lastBall?.seq || 0,
    innings: [previousInnings, currentInnings].filter(Boolean),
    previousInnings,
    currentInnings,
    freeHit,
    runIndex: lastBall.runNumber ?? Math.ceil(orderedIds.length / 2),
  }
}

export function getMatchSituationText({ currentInnings, previousInnings, battingName, bowlingName, status, winnerTeamName }) {
  if (status === 'scheduled') return 'Match has not started yet.'
  if (status === 'abandoned') return 'Match abandoned.'
  if (status === 'completed' && winnerTeamName) return `${winnerTeamName} won the match.`
  if (!currentInnings) return 'Waiting for play to start.'

  if (currentInnings.target != null) {
    const runsNeeded = currentInnings.target - currentInnings.runs
    const ballsLeft = currentInnings.ballLimit != null ? currentInnings.ballLimit - currentInnings.legalBalls : null
    if (runsNeeded <= 0) {
      const wicketsLeft = Math.max(0, 10 - currentInnings.wickets)
      return `${battingName || 'Batting side'} reached the target with ${wicketsLeft} wicket${wicketsLeft === 1 ? '' : 's'} remaining.`
    }
    if (ballsLeft != null && ballsLeft <= 0) {
      if (runsNeeded === 1) return 'Scores level — match tied.'
      return `${bowlingName || 'Bowling side'} defended the target by ${runsNeeded - 1} run${runsNeeded - 1 === 1 ? '' : 's'}.`
    }
    if (ballsLeft != null) {
      return `${battingName || 'Batting side'} need ${runsNeeded} run${runsNeeded === 1 ? '' : 's'} from ${ballsLeft} ball${ballsLeft === 1 ? '' : 's'}.`
    }
    return `Target ${currentInnings.target} · Need ${runsNeeded} more run${runsNeeded === 1 ? '' : 's'}.`
  }

  if (previousInnings && currentInnings.status === 'live') {
    return `${battingName || 'Chasing side'} chasing ${previousInnings.runs + 1}.`
  }

  return `${battingName || 'Batting side'} batting first${currentInnings.freeHit ? ' · Free hit next ball' : ''}.`
}

// Keep the header on one snapshot across signed-in and guest tabs.
export function selectLiveScore(stream, snapshot) {
  if (stream.lastSeq > 0 && stream.lastSeq >= (snapshot?.lastSeq ?? 0)) return stream
  if (!snapshot?.innings?.length) return stream
  return {
    currentInnings: snapshot.innings.at(-1),
    previousInnings: snapshot.innings.at(-2) ?? null,
    lastSeq: snapshot.lastSeq,
  }
}
