import { useMemo, useState } from 'react'
import { AlertCircle, Calendar, RefreshCw } from 'lucide-react'
import { useMatchesQuery } from '../hooks/useMatchData'
import { cn } from '../utils/format'
import { FeaturedMatchCard } from '../components/matches/FeaturedMatchCard'
import { MatchCard } from '../components/matches/MatchCard'
import { Button } from '../components/ui/Button'
import { MatchCardSkeleton, Skeleton } from '../components/ui/Skeleton'
import { StateNotice } from '../components/ui/StateNotice'

const STATUS_FILTERS = [
  { id: 'all', label: 'All' },
  { id: 'live', label: 'Live' },
  { id: 'scheduled', label: 'Upcoming' },
  { id: 'completed', label: 'Completed' },
]

export function HomePage() {
  const [filter, setFilter] = useState('all')
  const { data, isLoading, isError, error, refetch, isFetching } = useMatchesQuery({
    status: filter,
    page: 0,
    size: 20,
  })
  const allMatchesQuery = useMatchesQuery({ status: 'all', page: 0, size: 20 })

  const allMatches = useMemo(() => allMatchesQuery.data?.content || [], [allMatchesQuery.data])
  const filteredMatches = useMemo(() => data?.content || [], [data])

  const featuredMatch = useMemo(
    () =>
      allMatches.find((m) => m.publicId === 'demo') ||
      allMatches.find((m) => m.status === 'live') ||
      null,
    [allMatches]
  )

  const otherMatches = useMemo(() => {
    if (filter !== 'all' || !featuredMatch) return filteredMatches
    return filteredMatches.filter((m) => m.publicId !== featuredMatch.publicId)
  }, [filteredMatches, featuredMatch, filter])

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 py-6 space-y-8">
      {/* Featured Live Match */}
      <div>
        <div className="flex items-center justify-between gap-3 mb-3">
          <h1 className="text-lg font-bold tracking-tight text-[#F8FAFC]">Live Match Centre</h1>
          <Button
            variant="ghost"
            size="sm"
            onClick={() => {
              refetch()
              allMatchesQuery.refetch()
            }}
            disabled={isFetching}
          >
            <RefreshCw className={cn('h-3.5 w-3.5', isFetching && 'animate-spin')} aria-hidden="true" />
            <span>Refresh</span>
          </Button>
        </div>

        {allMatchesQuery.isLoading ? (
          <div className="border border-[#1E2D42] bg-[#111C2C] rounded-md p-6 space-y-4">
            <Skeleton className="h-5 w-40" />
            <Skeleton className="h-10 w-72" />
            <Skeleton className="h-10 w-64" />
            <Skeleton className="h-8 w-36" />
          </div>
        ) : allMatchesQuery.isError ? (
          <StateNotice
            icon={AlertCircle}
            tone="error"
            title="Could not connect to KrikBuzz backend"
            description={
              allMatchesQuery.error?.message ||
              'Ensure the Spring Boot server is running on port 8080 and refresh.'
            }
            action={
              <Button variant="secondary" size="sm" onClick={() => allMatchesQuery.refetch()}>
                <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
                <span>Retry</span>
              </Button>
            }
          />
        ) : featuredMatch ? (
          <FeaturedMatchCard match={featuredMatch} />
        ) : (
          <StateNotice
            icon={Calendar}
            title="No live matches right now"
            description="Check the upcoming or completed fixtures below."
          />
        )}
      </div>

      {/* Other Matches + Filters */}
      <section aria-label="Match schedule and results">
        <div className="flex flex-wrap items-center justify-between gap-3 mb-4">
          <h2 className="text-base font-bold text-[#F8FAFC]">
            {filter === 'all' ? 'More Matches' : `${STATUS_FILTERS.find((f) => f.id === filter)?.label} Matches`}
          </h2>
          <div className="flex items-center gap-1.5 flex-wrap" role="tablist" aria-label="Filter matches by status">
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
            title="Failed to load matches"
            description={error?.message || 'Unable to fetch match list from /api/matches.'}
            action={
              <Button variant="secondary" size="sm" onClick={() => refetch()}>
                Retry
              </Button>
            }
          />
        ) : otherMatches.length === 0 ? (
          <StateNotice
            icon={Calendar}
            title={filter === 'all' ? 'Only the featured demo match is currently seeded' : `No ${STATUS_FILTERS.find((f) => f.id === filter)?.label.toLowerCase()} matches`}
            description={
              filter === 'all'
                ? 'Open the live demo match centre above to follow ball-by-ball updates, predictions, leaderboard, and fan chat.'
                : 'Switch filter tabs to see other matches.'
            }
          />
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {otherMatches.map((match) => (
              <MatchCard key={match.publicId} match={match} />
            ))}
          </div>
        )}
      </section>
    </div>
  )
}
