import { createContext, useContext, useEffect, useId, useRef, useState, type ReactNode } from 'react'
import { X } from 'lucide-react'

const VittifyDialogHostContext = createContext<HTMLElement | null>(null)

export function useVittifyDialogHost(): HTMLElement | null {
  return useContext(VittifyDialogHostContext)
}

interface VittifyDialogProps {
  open: boolean
  onClose: () => void
  title?: string
  description?: string
  ariaLabel?: string
  closedBy?: 'any' | 'closerequest' | 'none'
  maxWidthPx?: number
  hideHeader?: boolean
  children: ReactNode
}

/**
 * Accessible native <dialog> modal following Modern Web Guidance:
 * - showModal() top-layer & native focus management (no manual trap/role/aria-modal)
 * - overscroll-behavior: contain scroll containment
 * - Safari pointerdown/pointerup fallback when closedby="any"
 */
export function VittifyDialog({
  open,
  onClose,
  title,
  description,
  ariaLabel,
  closedBy = 'any',
  maxWidthPx = 540,
  hideHeader = false,
  children,
}: VittifyDialogProps) {
  const dialogRef = useRef<HTMLDialogElement | null>(null)
  const [dialogHost, setDialogHost] = useState<HTMLElement | null>(null)
  const titleId = useId()
  const descId = useId()
  const onCloseRef = useRef(onClose)
  onCloseRef.current = onClose

  useEffect(() => {
    setDialogHost(dialogRef.current)
  }, [])

  useEffect(() => {
    const dialog = dialogRef.current
    if (!dialog) return

    if (open && !dialog.open) {
      dialog.showModal()
    } else if (!open && dialog.open) {
      dialog.close()
    }
  }, [open])

  useEffect(() => {
    const dialog = dialogRef.current
    if (!dialog) return

    const handleClose = () => {
      dialog.returnValue = ''
      onCloseRef.current()
    }

    const handleCancel = (e: Event) => {
      if (closedBy === 'none') {
        e.preventDefault()
      }
    }

    dialog.addEventListener('close', handleClose)
    dialog.addEventListener('cancel', handleCancel)
    return () => {
      dialog.removeEventListener('close', handleClose)
      dialog.removeEventListener('cancel', handleCancel)
    }
  }, [closedBy])

  useEffect(() => {
    if (!open || closedBy === 'none') return
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        const dialog = dialogRef.current
        if (dialog?.open) {
          e.preventDefault()
          dialog.close()
        }
      }
    }
    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
  }, [closedBy, open])

  // Safari fallback for light-dismiss when HTMLDialogElement.closedBy is unsupported
  useEffect(() => {
    const dialog = dialogRef.current
    if (!dialog || closedBy !== 'any' || 'closedBy' in HTMLDialogElement.prototype) return

    const isOutside = (e: PointerEvent) => {
      const r = dialog.getBoundingClientRect()
      return e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom
    }

    let pressedOutside = false
    const onDown = (e: PointerEvent) => {
      pressedOutside = isOutside(e)
    }
    const onUp = (e: PointerEvent) => {
      if (pressedOutside && isOutside(e)) {
        dialog.close()
      }
      pressedOutside = false
    }

    dialog.addEventListener('pointerdown', onDown)
    dialog.addEventListener('pointerup', onUp)
    return () => {
      dialog.removeEventListener('pointerdown', onDown)
      dialog.removeEventListener('pointerup', onUp)
    }
  }, [closedBy])

  return (
    <dialog
      ref={dialogRef}
      {...({ closedby: closedBy } as Record<string, string>)}
      aria-labelledby={!hideHeader && title ? titleId : undefined}
      aria-describedby={!hideHeader && description ? descId : undefined}
      aria-label={hideHeader || !title ? ariaLabel : undefined}
      style={{ '--v-dialog-max-width': `${maxWidthPx}px` } as React.CSSProperties}
      className="v-dialog v-squircle"
    >
      {!hideHeader && title && (
        <div className="flex items-start justify-between gap-4 border-b border-[var(--border-hairline)] px-6 py-5">
          <div className="space-y-1">
            <h1 id={titleId} className="v-type-h2 m-0 text-[var(--text-primary)]">
              {title}
            </h1>
            {description && (
              <p id={descId} className="v-type-compact m-0 text-[var(--text-secondary)]">
                {description}
              </p>
            )}
          </div>
          <button
            type="button"
            onClick={() => dialogRef.current?.close()}
            aria-label="Close dialog"
            className="v-tactile inline-flex h-11 w-11 shrink-0 cursor-pointer items-center justify-center rounded-[var(--radius-button)] border-0 bg-[var(--surface-high)] text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
          >
            <X className="h-4 w-4" aria-hidden="true" />
          </button>
        </div>
      )}
      <VittifyDialogHostContext.Provider value={dialogHost}>
        {children}
      </VittifyDialogHostContext.Provider>
    </dialog>
  )
}
