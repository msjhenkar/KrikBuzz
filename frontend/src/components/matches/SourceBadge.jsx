import { Badge } from '../ui/Badge'

const sources = {
  GROQ: ['primary', 'Groq AI'],
  MODEL: ['primary', 'AI provider'],
  LOCAL: ['secondary', 'Local'],
  LOCAL_QUOTA: ['warning', 'Local / daily quota reached'],
  LOCAL_LIMIT: ['warning', 'Local / request limit reached'],
  LOCAL_UNAVAILABLE: ['warning', 'Local / AI unavailable'],
}

export function SourceBadge({ source, question = false }) {
  const [tone, label] = sources[source] ?? ['neutral', 'Source unknown']
  return (
    <Badge tone={tone} className="normal-case tracking-normal">
      {question && sources[source] ? 'Question interpreted by ' : ''}{label}
    </Badge>
  )
}
