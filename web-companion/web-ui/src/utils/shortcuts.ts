import { useEffect, useRef } from 'react'
import type { AppRouteId } from '../theme/settingsStore'

export interface GlobalShortcutHandlers {
  onOpenCommandPalette?: () => void
  onOpenCheatsheet?: () => void
  onToggleMask?: () => void
  onQuickAdd?: () => void
  onNavigate?: (route: AppRouteId) => void
  onEscape?: () => void
  enabled?: boolean
}

const G_CHORD_ROUTES: Record<string, AppRouteId> = {
  h: 'home',
  i: 'analytics',
  t: 'transactions',
  a: 'accounts',
  b: 'budgets',
  s: 'shortcuts',
  ',': 'settings',
}

function isEditableElement(target: EventTarget | null): boolean {
  if (!(target instanceof HTMLElement)) return false
  const tag = target.tagName
  if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return true
  if (target.isContentEditable) return true
  return target.closest('[contenteditable="true"]') !== null
}

/**
 * Registers global keyboard shortcuts matching the Figma design system:
 * Ctrl/Cmd+K (Command Palette), Alt+N / N (Add Transaction), Shift+? (Cheatsheet),
 * M (Mask), G+H/I/T/A/B/S/, navigation chords, and Escape.
 */
export function useGlobalShortcuts(handlers: GlobalShortcutHandlers): void {
  const gPendingUntil = useRef<number>(0)
  const latest = useRef(handlers)
  latest.current = handlers

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if (latest.current.enabled === false || e.isComposing) return

      const key = e.key
      const lower = key.toLowerCase()
      const hasOpenDialog = Boolean(document.querySelector('dialog[open]'))

      if ((e.ctrlKey || e.metaKey) && lower === 'k') {
        e.preventDefault()
        gPendingUntil.current = 0
        latest.current.onOpenCommandPalette?.()
        return
      }

      // True global Add Transaction shortcut: Alt+N works anywhere (even inside inputs)
      if (e.altKey && !e.ctrlKey && !e.metaKey && lower === 'n') {
        if (!hasOpenDialog) {
          e.preventDefault()
          gPendingUntil.current = 0
          latest.current.onQuickAdd?.()
        }
        return
      }

      if (key === 'Escape') {
        gPendingUntil.current = 0
        latest.current.onEscape?.()
        return
      }

      if (isEditableElement(e.target) || hasOpenDialog || e.ctrlKey || e.metaKey || e.altKey) {
        return
      }

      if (key === '?' || (e.shiftKey && key === '/')) {
        e.preventDefault()
        gPendingUntil.current = 0
        latest.current.onOpenCheatsheet?.()
        return
      }

      const now = Date.now()
      if (gPendingUntil.current > now) {
        const targetRoute = G_CHORD_ROUTES[lower]
        gPendingUntil.current = 0
        if (targetRoute) {
          e.preventDefault()
          latest.current.onNavigate?.(targetRoute)
        }
        return
      }

      if (lower === 'g' && !e.shiftKey) {
        gPendingUntil.current = now + 900
        return
      }

      if (lower === 'n' && !e.shiftKey) {
        e.preventDefault()
        latest.current.onQuickAdd?.()
        return
      }

      if (lower === 'm' && !e.shiftKey) {
        e.preventDefault()
        latest.current.onToggleMask?.()
      }
    }

    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
  }, [])
}
