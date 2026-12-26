import { cn } from '../../utils/format'

const TONES = {
  live: 'bg-[#FF4545]/15 text-[#FF6B6B] border-[#FF4545]/40',
  primary: 'bg-[#00C896]/12 text-[#00C896] border-[#00C896]/35',
  secondary: 'bg-[#3B82F6]/15 text-[#60A5FA] border-[#3B82F6]/40',
  neutral: 'bg-[#162336] text-[#94A3B8] border-[#26364D]',
  warning: 'bg-amber-500/12 text-amber-300 border-amber-500/35',
}

export function Badge({ tone = 'neutral', dot = false, pulse = false, className = '', children }) {
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded border px-2 py-0.5 text-[11px] font-semibold uppercase tracking-wider',
        TONES[tone] || TONES.neutral,
        className
      )}
    >
      {dot && (
        <span
          className={cn(
            'h-1.5 w-1.5 rounded-full',
            tone === 'live'
              ? 'bg-[#FF4545]'
              : tone === 'primary'
                ? 'bg-[#00C896]'
                : tone === 'secondary'
                  ? 'bg-[#3B82F6]'
                  : 'bg-[#94A3B8]',
            pulse && 'animate-live-pulse'
          )}
        />
      )}
      {children}
    </span>
  )
}
