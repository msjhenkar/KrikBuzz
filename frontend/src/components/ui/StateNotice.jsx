import { cn } from '../../utils/format'

export function StateNotice({
  icon: Icon,
  title,
  description,
  action,
  tone = 'neutral',
  compact = false,
  className = '',
}) {
  const borderClass =
    tone === 'error'
      ? 'border-[#FF4545]/35 bg-[#FF4545]/6'
      : tone === 'warning'
        ? 'border-amber-500/35 bg-amber-500/6'
        : tone === 'info'
          ? 'border-[#3B82F6]/35 bg-[#3B82F6]/6'
          : 'border-[#1E2D42] bg-[#111C2C]'

  const iconClass =
    tone === 'error'
      ? 'text-[#FF6B6B]'
      : tone === 'warning'
        ? 'text-amber-300'
        : tone === 'info'
          ? 'text-[#60A5FA]'
          : 'text-[#94A3B8]'

  return (
    <div
      className={cn(
        'border rounded-md',
        compact ? 'px-4 py-3 flex items-center justify-between gap-3 flex-wrap' : 'px-5 py-8 text-center',
        borderClass,
        className
      )}
    >
      <div className={cn(compact ? 'flex items-center gap-3 text-left' : 'flex flex-col items-center gap-2.5')}>
        {Icon && <Icon className={cn(compact ? 'h-4 w-4 shrink-0' : 'h-6 w-6', iconClass)} aria-hidden="true" />}
        <div>
          <p className="text-sm font-semibold text-[#F8FAFC]">{title}</p>
          {description && (
            <p className={cn('text-xs text-[#94A3B8] leading-relaxed', !compact && 'mt-1 max-w-md mx-auto')}>
              {description}
            </p>
          )}
        </div>
      </div>
      {action && <div className={cn(!compact && 'mt-4 flex justify-center')}>{action}</div>}
    </div>
  )
}
