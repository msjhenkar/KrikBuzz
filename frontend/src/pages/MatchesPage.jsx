import { useState } from 'react'
import { AlertCircle, Calendar, RefreshCw } from 'lucide-react'
import { useMatchesQuery } from '../hooks/useMatchData'
import { cn } from '../utils/format'
import { MatchCard } from '../components/matches/MatchCard'
import { Button } from '../components/ui/Button'
import { MatchCardSkeleton } from '../components/ui/Skeleton'
import { StateNotice } from '../components/ui/StateNotice'

const STATUS_FILTERS = [
  { id: 'all', label: 'All' },
  { id: 'live', label: 'Live' },
  { id: 'scheduled', label: 'Upcoming' },
  { id: 'completed', label: 'Completed' },
]

export function MatchesPage() {
  const [filter, setFilter] = useState('all')
  const { data, isLoading, isError, error, refetch, isFetching } = useMatchesQuery({
    status: filter,
    page: 0,
    size: 50,
  })

  const matches = data?.content || []

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 py-6 space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-xl font-bold text-[#F8FAFC] tracking-tight">Matches</h1>
          <p className="text-xs text-[#94A3B8] mt-1">
            Browse live, upcoming, and completed fixtures from the backend.
          </p>
        </div>

        <div className="flex items-center gap-2 flex-wrap">
          <div className="flex items-center gap-1.5" role="tablist" aria-label="Filter matches by status">
            {STATUS_FILTERS.map((item) => (
              <button
                key={item.id}
                type="button"
                role="tab"
                aria-selected={filter === item.id}
                onClick={() => setFilter(item.id)}
                className={cn(
                  'h-8 px-3 rounded border text-xs font-medium transition-colors',
                  filter === item.id
                    ? 'border-[#00C896] bg-[#00C896]/12 text-[#00C896]'
                    : 'border-[#1E2D42] bg-[#111C2C] text-[#94A3B8] hover:text-[#F8FAFC]'
                )}
              >
                {item.label}
              </button>
            ))}
          </div>
          <Button variant="ghost" size="sm" onClick={() => refetch()} disabled={isFetching}>
            <RefreshCw className={cn('h-3.5 w-3.5', isFetching && 'animate-spin')} aria-hidden="true" />
            <span>Refresh</span>
          </Button>
        </div>
      </div>

      {isLoading ? (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          <MatchCardSkeleton />
          <MatchCardSkeleton />
          <MatchCardSkeleton />
        </div>
      ) : isError ? (
        <StateNotice
          icon={AlertCircle}
          tone="error"
          title="Could not load matches"
          description={error?.message || 'Unable to reach /api/matches.'}
          action={
            <Button variant="secondary" size="sm" onClick={() => refetch()}>
              Retry
            </Button>
          }
        />
      ) : matches.length === 0 ? (
        <StateNotice
          icon={Calendar}
          title={`No ${filter === 'all' ? '' : `${filter} `}matches found`}
          description="Try selecting a different status filter or check back once more fixtures are created."
        />
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          {matches.map((match) => (
            <MatchCard key={match.publicId} match={match} />
          ))}
        </div>
      )}
    </div>
  )
}
