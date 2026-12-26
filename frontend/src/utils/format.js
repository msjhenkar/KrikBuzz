const timeFormatter = new Intl.DateTimeFormat(undefined, {
  hour: 'numeric',
  minute: '2-digit',
})

const dateTimeFormatter = new Intl.DateTimeFormat(undefined, {
  month: 'short',
  day: 'numeric',
  hour: 'numeric',
  minute: '2-digit',
})

export function formatTime(isoString) {
  if (!isoString) return ''
  const date = new Date(isoString)
  if (Number.isNaN(date.getTime())) return ''
  return timeFormatter.format(date)
}

export function formatMatchDate(isoString) {
  if (!isoString) return 'Continuous Live'
  const date = new Date(isoString)
  if (Number.isNaN(date.getTime())) return 'Schedule TBA'
  return dateTimeFormatter.format(date)
}

export function decodeJwtExpiry(token) {
  if (!token || typeof token !== 'string') return null
  const parts = token.split('.')
  if (parts.length !== 3) return null
  try {
    const payload = JSON.parse(atob(parts[1].replace(/-/g, '+').replace(/_/g, '/')))
    return typeof payload.exp === 'number' ? payload.exp * 1000 : null
  } catch {
    return null
  }
}

export function formatMatchStatus(status) {
  switch (String(status || '').toLowerCase()) {
    case 'live':
      return 'Live'
    case 'scheduled':
      return 'Upcoming'
    case 'completed':
      return 'Completed'
    case 'abandoned':
      return 'Abandoned'
    default:
      return status ? String(status) : 'Unknown'
  }
}

export function cn(...classes) {
  return classes.filter(Boolean).join(' ')
}
