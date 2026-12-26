import { cn } from '../../utils/format'

export function TeamMonogram({ shortName = 'TM', active = false, size = 'md', className = '' }) {
  return (
    <span
      aria-hidden="true"
      className={cn(
        'inline-flex items-center justify-center rounded border font-bold tracking-wider uppercase shrink-0 tabular',
        size === 'sm' ? 'h-7 w-10 text-[11px]' : size === 'lg' ? 'h-10 w-12 text-xs' : 'h-8 w-11 text-[11px]',
        active
          ? 'border-[#00C896]/50 bg-[#00C896]/12 text-[#00C896]'
          : 'border-[#2B3E59] bg-[#162336] text-[#F8FAFC]',
        className
      )}
    >
      {String(shortName).slice(0, 4)}
    </span>
  )
}
