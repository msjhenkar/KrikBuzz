/**
 * Over prediction eligibility, locking, scoring rules, and error classification.
 * Mirrors backend PredictionService.java and PREDICTIONS.md.
 */

export const PREDICTION_BUCKETS = [
  { id: '0-5', label: '0–5', subtitle: 'Quiet over' },
  { id: '6-10', label: '6–10', subtitle: 'Balanced over' },
  { id: '11+', label: '11+', subtitle: 'Big over' },
]

export function getBucketForRuns(runs) {
  const total = Number(runs) || 0
  if (total <= 5) return '0-5'
  if (total <= 10) return '6-10'
  return '11+'
}

export function calculatePredictionPoints(pickedBucket, actualBucket) {
  if (!pickedBucket || !actualBucket) return null
  if (pickedBucket === actualBucket) return 10
  if (pickedBucket === '6-10' || actualBucket === '6-10') return 3
  return 0
}

export function isPickForTarget(pick, board) {
  if (!pick || !board?.next) return false
  return (
    pick.runId === board.runId &&
    pick.innings === board.next.innings &&
    pick.over === board.next.over
  )
}

export function evaluatePredictionEligibility({ board, user, pick, isConnected, isSubmitting, checkingPick, pickError }) {
  if (!board) {
    return {
      canSubmit: false,
      state: 'loading',
      reason: 'Waiting for live prediction window from the server.',
      isLocked: false,
      isGuest: !user,
      isNonFan: Boolean(user && user.role !== 'FAN'),
    }
  }

  if (!isConnected) {
    return {
      canSubmit: false,
      state: 'disconnected',
      reason: 'Reconnect to the live stream to submit a prediction.',
      isLocked: false,
      isGuest: !user,
      isNonFan: Boolean(user && user.role !== 'FAN'),
    }
  }

  if (!board.next) {
    return {
      canSubmit: false,
      state: 'closed',
      reason: 'Prediction window is closed. Waiting for the next innings or match loop.',
      isLocked: false,
      isGuest: !user,
      isNonFan: Boolean(user && user.role !== 'FAN'),
    }
  }

  if (!user) {
    return {
      canSubmit: false,
      state: 'guest',
      reason: 'Sign in with a fan account to lock in your over prediction.',
      isLocked: false,
      isGuest: true,
      isNonFan: false,
    }
  }

  if (user.role !== 'FAN') {
    return {
      canSubmit: false,
      state: 'forbidden_role',
      reason: 'Predictions require a FAN account. Admin accounts cannot submit picks.',
      isLocked: false,
      isGuest: false,
      isNonFan: true,
    }
  }

  if (isPickForTarget(pick, board)) {
    return {
      canSubmit: false,
      state: 'locked',
      reason: `Locked in: ${pick.bucket} runs for Innings ${pick.innings}, Over ${pick.over}.`,
      isLocked: true,
      isGuest: false,
      isNonFan: false,
    }
  }

  if (checkingPick || pickError) {
    return {
      canSubmit: false,
      state: checkingPick ? 'checking' : 'lookup_failed',
      reason: checkingPick ? 'Checking your saved prediction...' : 'Could not verify your prediction.',
      isLocked: false,
      isGuest: false,
      isNonFan: false,
    }
  }

  if (isSubmitting) {
    return {
      canSubmit: false,
      state: 'submitting',
      reason: 'Submitting your prediction…',
      isLocked: false,
      isGuest: false,
      isNonFan: false,
    }
  }

  return {
    canSubmit: true,
    state: 'open',
    reason: 'One pick per over. Wides and no-balls lock the over immediately.',
    isLocked: false,
    isGuest: false,
    isNonFan: false,
  }
}

export function classifyPredictionError(error) {
  const status = error?.status
  const message = String(error?.message || '')

  if (status === 401) {
    return {
      kind: 'expired_session',
      title: 'Session expired',
      message: 'Please sign in again to submit predictions.',
    }
  }

  if (status === 403) {
    return {
      kind: 'forbidden_role',
      title: 'Fan account required',
      message: 'Only FAN accounts are allowed to submit over predictions.',
    }
  }

  if (status === 409) {
    if (/already predicted/i.test(message)) {
      return {
        kind: 'duplicate',
        title: 'Already predicted',
        message: 'You already locked in a pick for this over.',
      }
    }
    return {
      kind: 'stale_or_closed',
      title: 'Prediction window moved on',
      message:
        message ||
        'This over already started or the demo match looped. Check the refreshed target over and try again.',
    }
  }

  if (status === 400) {
    return {
      kind: 'invalid',
      title: 'Invalid pick',
      message: message || 'Choose one of the supported run ranges (0–5, 6–10, 11+).',
    }
  }

  if (status === 404) {
    return {
      kind: 'not_found',
      title: 'Match unavailable',
      message: 'This match could not be found.',
    }
  }

  return {
    kind: 'network',
    title: 'Submission unconfirmed',
    message: message || 'Could not confirm your prediction. Check your connection and try again.',
  }
}
