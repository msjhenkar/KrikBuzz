import { cn } from '../../utils/format'

const VARIANTS = {
  primary:
    'bg-[#00C896] text-[#062018] hover:bg-[#00B084] border border-[#00C896] font-semibold',
  secondary:
    'bg-[#162336] text-[#F8FAFC] hover:bg-[#1E2F47] border border-[#2B3E59] font-medium',
  ghost:
    'bg-transparent text-[#94A3B8] hover:text-[#F8FAFC] hover:bg-[#162336] border border-transparent font-medium',
  danger:
    'bg-[#FF4545]/12 text-[#FF6B6B] hover:bg-[#FF4545]/20 border border-[#FF4545]/40 font-medium',
  outline:
    'bg-transparent text-[#F8FAFC] hover:bg-[#162336] border border-[#2B3E59] font-medium',
}

const SIZES = {
  sm: 'h-8 px-3 text-xs gap-1.5 rounded',
  md: 'h-9 px-3.5 text-sm gap-2 rounded-md',
  lg: 'h-10 px-5 text-sm gap-2 rounded-md',
}

export function Button({
  variant = 'secondary',
  size = 'md',
  className = '',
  type = 'button',
  disabled = false,
  children,
  ...props
}) {
  return (
    <button
      type={type}
      disabled={disabled}
      className={cn(
        'inline-flex items-center justify-center whitespace-nowrap transition-colors duration-150 focus-visible:outline-2 focus-visible:outline-[#00C896] focus-visible:outline-offset-2 disabled:opacity-45 disabled:cursor-not-allowed',
        VARIANTS[variant] || VARIANTS.secondary,
        SIZES[size] || SIZES.md,
        className
      )}
      {...props}
    >
      {children}
    </button>
  )
}
