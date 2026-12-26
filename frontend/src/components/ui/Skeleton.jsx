import { cn } from '../../utils/format'

export function Skeleton({ className = '' }) {
  return <div className={cn('skeleton-block rounded', className)} aria-hidden="true" />
}

export function MatchCardSkeleton() {
  return (
    <div className="border border-[#1E2D42] bg-[#111C2C] rounded-md p-4">
      <div className="flex items-center justify-between mb-4">
        <Skeleton className="h-4 w-20" />
        <Skeleton className="h-4 w-16" />
      </div>
      <div className="space-y-3 mb-4">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <Skeleton className="h-7 w-7 rounded" />
            <Skeleton className="h-4 w-24" />
          </div>
          <Skeleton className="h-5 w-16" />
        </div>
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <Skeleton className="h-7 w-7 rounded" />
            <Skeleton className="h-4 w-24" />
          </div>
          <Skeleton className="h-5 w-14" />
        </div>
      </div>
      <div className="flex items-center justify-between pt-3 border-t border-[#1E2D42]">
        <Skeleton className="h-3.5 w-32" />
        <Skeleton className="h-7 w-24" />
      </div>
    </div>
  )
}

export function ScoreHeaderSkeleton() {
  return (
    <div className="border-b border-[#1E2D42] bg-[#111C2C]">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 py-5 space-y-4">
        <div className="flex items-center justify-between">
          <Skeleton className="h-5 w-36" />
          <Skeleton className="h-5 w-24" />
        </div>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div className="space-y-2">
            <Skeleton className="h-8 w-52" />
            <Skeleton className="h-11 w-44" />
          </div>
          <div className="flex flex-wrap gap-2 md:justify-end items-end">
            <Skeleton className="h-7 w-7 rounded" />
            <Skeleton className="h-7 w-7 rounded" />
            <Skeleton className="h-7 w-7 rounded" />
            <Skeleton className="h-7 w-7 rounded" />
            <Skeleton className="h-7 w-7 rounded" />
            <Skeleton className="h-7 w-7 rounded" />
          </div>
        </div>
      </div>
    </div>
  )
}
