import { getDeliveryDisplay } from '../../utils/cricket'
import { cn } from '../../utils/format'

const VARIANT_STYLES = {
  wicket: 'bg-[#FF4545] text-white border-[#FF4545]',
  six: 'bg-[#00C896] text-[#052018] border-[#00C896]',
  four: 'bg-[#3B82F6] text-white border-[#3B82F6]',
  extra: 'bg-amber-500/20 text-amber-300 border-amber-500/50',
  run: 'bg-[#1A293F] text-[#F8FAFC] border-[#2B3E59]',
  dot: 'bg-[#0D1726] text-[#94A3B8] border-[#1E2D42]',
}

export function DeliveryBadge({ ball, size = 'md', className = '' }) {
  const { label, variant, description } = getDeliveryDisplay(ball)
  const isWide = label.length >= 3

  return (
    <span
      title={description}
      aria-label={description}
      className={cn(
        'inline-flex items-center justify-center rounded border font-bold tabular select-none shrink-0',
        size === 'sm' ? 'h-6 min-w-6 text-[10px]' : size === 'lg' ? 'h-8 min-w-8 text-xs' : 'h-7 min-w-7 text-[11px]',
        isWide ? 'px-1.5' : 'px-1',
        VARIANT_STYLES[variant] || VARIANT_STYLES.dot,
        className
      )}
    >
      {label}
    </span>
  )
}
