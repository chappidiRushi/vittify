import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from 'react'
import { CheckCircle2, Info, AlertTriangle, X } from 'lucide-react'
import type { StatusTone } from '../../theme/tokens'

export interface ToastOptions {
  id?: string
  message: string
  tone?: Exclude<StatusTone, 'neutral' | 'teal'> | 'neutral'
  durationMs?: number
  undoLabel?: string
  onUndo?: () => void
}

interface ActiveToast extends ToastOptions {
  id: string
  tone: 'mint' | 'lavender' | 'amber' | 'coral' | 'neutral'
}

interface ToastContextValue {
  showToast: (options: ToastOptions) => void
  dismissToast: (id: string) => void
}

const ToastContext = createContext<ToastContextValue | null>(null)

const BORDER_TONES: Record<ActiveToast['tone'], string> = {
  mint: 'border-[color-mix(in_oklab,var(--financial-income)_45%,transparent)]',
  lavender: 'border-[color-mix(in_oklab,var(--accent-primary)_45%,transparent)]',
  amber: 'border-[color-mix(in_oklab,var(--financial-credit)_45%,transparent)]',
  coral: 'border-[color-mix(in_oklab,var(--financial-expense)_45%,transparent)]',
  neutral: 'border-[var(--border-hairline)]',
}

/**
 * Figma Feedback/UndoToast container + centralized polite/assertive live regions.
 */
export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<ActiveToast[]>([])
  const [politeMsg, setPoliteMsg] = useState('')
  const [assertiveMsg, setAssertiveMsg] = useState('')
  const timers = useRef<Map<string, number>>(new Map())

  const dismissToast = useCallback((id: string) => {
    const timer = timers.current.get(id)
    if (timer !== undefined) {
      window.clearTimeout(timer)
      timers.current.delete(id)
    }
    setToasts((prev) => prev.filter((t) => t.id !== id))
  }, [])

  const showToast = useCallback(
    (options: ToastOptions) => {
      const id = options.id ?? `${Date.now()}-${Math.random().toString(36).slice(2, 7)}`
      const tone = options.tone ?? 'mint'
      const durationMs = options.durationMs ?? (options.onUndo ? 6000 : 4000)

      setToasts((prev) => [...prev.slice(-2), { ...options, id, tone }])
      if (tone === 'coral') {
        setAssertiveMsg(options.message)
      } else {
        setPoliteMsg(options.message)
      }

      if (durationMs > 0) {
        const timer = window.setTimeout(() => {
          dismissToast(id)
        }, durationMs)
        timers.current.set(id, timer)
      }
    },
    [dismissToast],
  )

  useEffect(() => {
    const activeTimers = timers.current
    return () => {
      activeTimers.forEach((timer) => window.clearTimeout(timer))
      activeTimers.clear()
    }
  }, [])

  const value = useMemo<ToastContextValue>(
    () => ({ showToast, dismissToast }),
    [showToast, dismissToast],
  )

  return (
    <ToastContext.Provider value={value}>
      {children}

      {/* Centralized accessible announcement regions */}
      <div role="status" aria-live="polite" aria-atomic="true" className="v-visually-hidden">
        {politeMsg}
      </div>
      <div role="alert" aria-live="assertive" aria-atomic="true" className="v-visually-hidden">
        {assertiveMsg}
      </div>

      {toasts.length > 0 && (
        <div
          aria-label="Notifications"
          className="pointer-events-none fixed right-4 bottom-24 z-50 flex w-[min(92vw,390px)] flex-col gap-2.5 md:bottom-5"
        >
          {toasts.map((toast) => {
            const Icon =
              toast.tone === 'coral'
                ? AlertTriangle
                : toast.tone === 'mint'
                  ? CheckCircle2
                  : Info
            const iconColor =
              toast.tone === 'coral'
                ? 'text-[var(--financial-expense)]'
                : toast.tone === 'amber'
                  ? 'text-[var(--financial-credit)]'
                  : toast.tone === 'lavender'
                    ? 'text-[var(--accent-primary)]'
                    : 'text-[var(--financial-income)]'

            return (
              <div
                key={toast.id}
                className={`v-squircle pointer-events-auto flex min-h-14 items-center justify-between gap-3 rounded-[var(--radius-button)] border bg-[var(--surface-highest)] px-4 py-2.5 shadow-[var(--shadow-modal)] ${BORDER_TONES[toast.tone]}`}
              >
                <div className="flex min-w-0 items-center gap-2.5">
                  <Icon className={`h-4 w-4 shrink-0 ${iconColor}`} aria-hidden="true" />
                  <p className="v-type-compact m-0 truncate font-semibold text-[var(--text-primary)]">
                    {toast.message}
                  </p>
                </div>

                <div className="flex shrink-0 items-center gap-1.5">
                  {toast.onUndo && (
                    <button
                      type="button"
                      onClick={() => {
                        toast.onUndo?.()
                        dismissToast(toast.id)
                      }}
                      className="v-tactile min-h-9 cursor-pointer rounded-[12px] border-0 bg-[color-mix(in_oklab,var(--financial-income)_18%,transparent)] px-3 text-xs font-bold text-[var(--financial-income)]"
                    >
                      {toast.undoLabel ?? 'Undo'}
                    </button>
                  )}
                  <button
                    type="button"
                    onClick={() => dismissToast(toast.id)}
                    aria-label="Dismiss notification"
                    className="inline-flex h-9 w-9 cursor-pointer items-center justify-center rounded-[12px] border-0 bg-transparent text-[var(--text-muted)] hover:bg-[var(--surface-high)] hover:text-[var(--text-primary)]"
                  >
                    <X className="h-3.5 w-3.5" aria-hidden="true" />
                  </button>
                </div>
              </div>
            )
          })}
        </div>
      )}
    </ToastContext.Provider>
  )
}

export function useToast(): ToastContextValue {
  const ctx = useContext(ToastContext)
  if (!ctx) {
    throw new Error('useToast must be used inside ToastProvider')
  }
  return ctx
}
