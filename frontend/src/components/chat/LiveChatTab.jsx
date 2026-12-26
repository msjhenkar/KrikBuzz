import { useEffect, useRef, useState } from 'react'
import { AlertCircle, ArrowDown, Lock, MessageSquare, Send, ShieldAlert } from 'lucide-react'
import { postChatMessage } from '../../api/chat'
import { useAuth } from '../../context/AuthContext'
import { formatTime } from '../../utils/format'
import { cn } from '../../utils/format'
import { Button } from '../ui/Button'
import { ConnectionStatus } from '../ui/ConnectionStatus'
import { StateNotice } from '../ui/StateNotice'

const MAX_LENGTH = 500

export function LiveChatTab({ publicId, messages, streamStatus, reconnectAttempt, onReconnect }) {
  const { user, isAuthenticated, isFan, openAuthModal } = useAuth()
  const [text, setText] = useState('')
  const [sending, setSending] = useState(false)
  const [cooldownSec, setCooldownSec] = useState(0)
  const [notice, setNotice] = useState(null)
  const [hasUnread, setHasUnread] = useState(false)
  const listRef = useRef(null)

  // Countdown for HTTP 429 Retry-After rate limit
  useEffect(() => {
    if (cooldownSec <= 0) return undefined
    const timer = setTimeout(() => setCooldownSec((s) => Math.max(0, s - 1)), 1000)
    return () => clearTimeout(timer)
  }, [cooldownSec])

  // Smart auto-scroll when near bottom or own message arrives
  useEffect(() => {
    const el = listRef.current
    if (!el || messages.length === 0) return
    const last = messages[messages.length - 1]
    const nearBottom = el.scrollHeight - el.scrollTop - el.clientHeight < 64
    if (nearBottom || (user && last.userId === user.id)) {
      el.scrollTop = el.scrollHeight
      setHasUnread(false)
    } else {
      setHasUnread(true)
    }
  }, [messages, user])

  const scrollToBottom = () => {
    if (listRef.current) {
      listRef.current.scrollTop = listRef.current.scrollHeight
    }
    setHasUnread(false)
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (!isAuthenticated) {
      openAuthModal('login', 'Sign in with a fan account to join the live chat.')
      return
    }
    if (!isFan || cooldownSec > 0 || sending) return

    const trimmed = text.trim()
    if (!trimmed) {
      setNotice({ type: 'error', text: 'Enter a message before sending.' })
      return
    }
    if (trimmed.length > MAX_LENGTH) {
      setNotice({ type: 'error', text: `Messages are limited to ${MAX_LENGTH} characters.` })
      return
    }

    setSending(true)
    setNotice({ type: 'info', text: 'Checking message with moderation…' })
    try {
      await postChatMessage(publicId, trimmed)
      setText('')
      setNotice(null)
    } catch (err) {
      if (err?.status === 429) {
        const retry = err.retryAfter || err.data?.retryAfter || 10
        setCooldownSec(retry)
        setNotice({ type: 'error', text: `Rate limit reached (5 messages / 10s). Wait ${retry}s.` })
      } else if (err?.status === 422) {
        setNotice({
          type: 'error',
          text: err.message || 'Message blocked by moderation. Keep chat respectful.',
        })
      } else if (err?.status === 503) {
        setNotice({
          type: 'error',
          text: 'Chat moderation is temporarily unavailable. Please try again later.',
        })
      } else if (err?.status === 401) {
        openAuthModal('login', 'Your session expired. Sign in again to chat.')
        setNotice({ type: 'error', text: 'Session expired. Sign in again.' })
      } else if (err?.status === 403) {
        setNotice({ type: 'error', text: 'Only FAN accounts can post messages.' })
      } else {
        setNotice({
          type: 'error',
          text: err?.message || 'Could not confirm delivery. Check chat before retrying.',
        })
      }
    } finally {
      setSending(false)
    }
  }

  return (
    <section className="border border-[#1E2D42] bg-[#111C2C] rounded-md flex flex-col h-[560px]">
      {/* Header */}
      <header className="px-4 py-3 border-b border-[#1E2D42] bg-[#0D1726] flex items-center justify-between gap-2 shrink-0">
        <div className="flex items-center gap-2">
          <MessageSquare className="h-4 w-4 text-[#00C896]" aria-hidden="true" />
          <h2 className="text-sm font-semibold text-[#F8FAFC]">Live Fan Chat</h2>
          <span className="text-[11px] text-[#64748B] hidden sm:inline">· Moderated</span>
        </div>
        <ConnectionStatus
          status={streamStatus}
          reconnectAttempt={reconnectAttempt}
          onReconnect={onReconnect}
        />
      </header>

      {/* Message list */}
      <div
        ref={listRef}
        onScroll={(e) => {
          const el = e.currentTarget
          if (el.scrollHeight - el.scrollTop - el.clientHeight < 16) setHasUnread(false)
        }}
        className="relative flex-1 overflow-y-auto px-4 py-3 space-y-3"
      >
        {messages.length === 0 ? (
          <div className="h-full flex items-center justify-center">
            <p className="text-xs text-[#64748B] text-center max-w-xs">
              {streamStatus === 'connecting'
                ? 'Connecting to live fan chat…'
                : 'No approved messages yet. Start the conversation!'}
            </p>
          </div>
        ) : (
          messages.map((msg) => {
            const mine = user && msg.userId === user.id
            return (
              <article
                key={msg.id}
                className={cn(
                  'rounded-md border px-3 py-2 text-sm',
                  mine
                    ? 'border-[#00C896]/35 bg-[#00C896]/8'
                    : 'border-[#1E2D42] bg-[#0B1422]'
                )}
              >
                <div className="flex items-baseline justify-between gap-2 mb-0.5">
                  <span
                    className={cn(
                      'text-xs font-semibold truncate',
                      mine ? 'text-[#00C896]' : 'text-[#F8FAFC]'
                    )}
                  >
                    {msg.name}
                    {mine ? ' (You)' : ''}
                  </span>
                  <time
                    dateTime={msg.createdAt}
                    className="text-[10px] text-[#64748B] tabular shrink-0"
                  >
                    {formatTime(msg.createdAt)}
                  </time>
                </div>
                <p className="text-xs text-[#E2E8F0] leading-relaxed break-words whitespace-pre-wrap">
                  {msg.text}
                </p>
              </article>
            )
          })
        )}
      </div>

      {/* Unread jump button */}
      {hasUnread && (
        <div className="px-4 py-1.5 bg-[#0D1726] border-t border-[#1E2D42] flex justify-center shrink-0">
          <button
            type="button"
            onClick={scrollToBottom}
            className="inline-flex items-center gap-1 text-xs font-semibold text-[#00C896] hover:underline"
          >
            <ArrowDown className="h-3.5 w-3.5" aria-hidden="true" />
            <span>New messages</span>
          </button>
        </div>
      )}

      {/* Composer */}
      <footer className="p-3 border-t border-[#1E2D42] bg-[#0D1726] shrink-0 space-y-2">
        {!isAuthenticated ? (
          <StateNotice
            compact
            tone="info"
            icon={Lock}
            title="Sign in to post in live chat"
            description="Everyone can read approved messages."
            action={
              <Button
                variant="primary"
                size="sm"
                onClick={() => openAuthModal('login', 'Sign in with a fan account to send chat messages.')}
              >
                Sign in
              </Button>
            }
          />
        ) : !isFan ? (
          <StateNotice
            compact
            tone="warning"
            icon={ShieldAlert}
            title="FAN account required to chat"
            description="Backend SecurityConfig restricts POST /api/matches/{id}/chat to FAN accounts."
          />
        ) : (
          <>
            {notice && (
              <div
                className={cn(
                  'flex items-center gap-1.5 text-xs',
                  notice.type === 'error' ? 'text-[#FF6B6B]' : 'text-[#94A3B8]'
                )}
                role="status"
              >
                {notice.type === 'error' && <AlertCircle className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />}
                <span>{notice.text}</span>
              </div>
            )}

            <form onSubmit={handleSubmit} className="flex items-end gap-2">
              <div className="flex-1 min-w-0">
                <label htmlFor="kb-chat-input" className="sr-only">
                  Chat message
                </label>
                <input
                  id="kb-chat-input"
                  type="text"
                  maxLength={MAX_LENGTH}
                  value={text}
                  onChange={(e) => setText(e.target.value)}
                  disabled={sending || streamStatus !== 'live'}
                  placeholder={
                    streamStatus === 'live'
                      ? 'Share your take on the match…'
                      : 'Reconnecting to chat…'
                  }
                  className="w-full h-10 rounded-md border border-[#2B3E59] bg-[#080F19] px-3 text-sm text-[#F8FAFC] placeholder:text-[#64748B] focus:border-[#00C896] focus:outline-none disabled:opacity-50"
                />
                <div className="flex items-center justify-between mt-1 text-[10px] text-[#64748B] tabular">
                  <span>5 messages per 10s · AI/local moderation</span>
                  <span className={cn(text.length > 460 && 'text-amber-300')}>
                    {text.length}/{MAX_LENGTH}
                  </span>
                </div>
              </div>
              <Button
                type="submit"
                variant="primary"
                className="h-10 px-4 mb-4 shrink-0"
                disabled={sending || cooldownSec > 0 || streamStatus !== 'live' || !text.trim()}
              >
                <Send className="h-3.5 w-3.5" aria-hidden="true" />
                <span>{cooldownSec > 0 ? `${cooldownSec}s` : 'Send'}</span>
              </Button>
            </form>
          </>
        )}
      </footer>
    </section>
  )
}
