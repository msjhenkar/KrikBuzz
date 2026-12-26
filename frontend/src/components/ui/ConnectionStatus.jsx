import { RefreshCw, Wifi, WifiOff } from 'lucide-react'
import { cn } from '../../utils/format'

export function ConnectionStatus({
  status = 'disconnected',
  label,
  reconnectAttempt = 0,
  onReconnect,
  className = '',
}) {
  const isLive = status === 'live'
  const isConnecting = status === 'connecting' || status === 'reconnecting'

  const text =
    label ||
    (isLive
      ? 'Live'
      : status === 'reconnecting'
        ? `Reconnecting${reconnectAttempt > 0 ? ` (${reconnectAttempt})` : ''}`
        : status === 'connecting'
          ? 'Connecting'
          : 'Offline')

  return (
    <div
      className={cn(
        'inline-flex items-center gap-1.5 rounded border px-2 py-0.5 text-[11px] font-medium tabular',
        isLive
          ? 'border-[#00C896]/35 bg-[#00C896]/10 text-[#00C896]'
          : isConnecting
            ? 'border-amber-500/35 bg-amber-500/10 text-amber-300'
            : 'border-[#FF4545]/35 bg-[#FF4545]/10 text-[#FF6B6B]',
        className
      )}
      role="status"
      aria-live="polite"
    >
      {isLive ? (
        <span className="h-1.5 w-1.5 rounded-full bg-[#00C896] animate-live-pulse" aria-hidden="true" />
      ) : isConnecting ? (
        <RefreshCw className="h-3 w-3 animate-spin" aria-hidden="true" />
      ) : (
        <WifiOff className="h-3 w-3" aria-hidden="true" />
      )}
      <span>{text}</span>
      {!isLive && !isConnecting && onReconnect && (
        <button
          type="button"
          onClick={onReconnect}
          className="ml-1 underline underline-offset-2 hover:text-[#F8FAFC]"
          aria-label="Reconnect live stream"
        >
          Retry
        </button>
      )}
      {isLive && <Wifi className="sr-only" aria-hidden="true" />}
    </div>
  )
}
