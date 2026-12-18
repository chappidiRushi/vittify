import { useCallback, useEffect, useState, type ReactNode } from 'react'
import { useCompanion } from '../../state/CompanionProvider'
import {
  resolveActiveNavRoute,
  destinationForRoute,
  type AppDestination,
} from '../../navigation/router'
import type { AppRouteId } from '../../theme/settingsStore'
import { useVittifyTheme } from '../../theme/ThemeProvider'
import { useGlobalShortcuts } from '../../utils/shortcuts'
import { TransactionEditorModal } from '../modals/TransactionEditorModal'
import { CommandPalette } from '../overlays/CommandPalette'
import { KeyboardCheatsheetModal } from '../overlays/KeyboardCheatsheetModal'
import { useToast } from '../overlays/ToastHost'
import { MobileBottomBar } from './MobileBottomBar'
import { NavigationRail } from './NavigationRail'
import { TopHeaderBar } from './TopHeaderBar'

interface AppShellProps {
  destination: AppDestination
  onNavigate: (dest: AppDestination) => void
  children: ReactNode
}

/**
 * Adaptive Material 3 Expressive workspace shell:
 * - Desktop: Expanded 240px or Collapsed 76px NavigationRail + TopHeaderBar
 * - Mobile (<768px): Compact Header + Floating MobileBottomBar
 * - Global keyboard shortcuts: Ctrl+K, Shift+?, N, M, G+H/T/A/B/S/,, Esc
 */
export function AppShell({ destination, onNavigate, children }: AppShellProps) {
  const activeRoute = resolveActiveNavRoute(destination)
  const navigateByRouteId = useCallback(
    (route: AppRouteId) => onNavigate(destinationForRoute(route)),
    [onNavigate],
  )
  const { overview, wsStatus, isRefreshingOverview, refreshOverview, disconnect } = useCompanion()
  const { settings, togglePrivacyMask } = useVittifyTheme()
  const { showToast } = useToast()

  const [paletteOpen, setPaletteOpen] = useState(false)
  const [cheatsheetOpen, setCheatsheetOpen] = useState(false)
  const [quickAddOpen, setQuickAddOpen] = useState(() => {
    return new URLSearchParams(window.location.search).get('action') === 'add'
  })

  useEffect(() => {
    const params = new URLSearchParams(window.location.search)
    if (params.get('action') === 'add') {
      setQuickAddOpen(true)
      params.delete('action')
      const qs = params.toString()
      const cleanUrl = `${window.location.pathname}${qs ? `?${qs}` : ''}`
      window.history.replaceState(null, '', cleanUrl)
    }
  }, [destination])

  const handleQuickAdd = useCallback(() => {
    setQuickAddOpen(true)
  }, [])

  const handleToggleMask = useCallback(() => {
    togglePrivacyMask()
    showToast({
      message: settings.privacyMask ? 'Amounts revealed' : 'Privacy mask enabled',
      tone: 'neutral',
      durationMs: 2200,
    })
  }, [settings.privacyMask, showToast, togglePrivacyMask])

  useGlobalShortcuts({
    enabled: !paletteOpen && !cheatsheetOpen && !quickAddOpen,
    onOpenCommandPalette: () => setPaletteOpen(true),
    onOpenCheatsheet: () => setCheatsheetOpen(true),
    onToggleMask: handleToggleMask,
    onQuickAdd: handleQuickAdd,
    onNavigate: navigateByRouteId,
  })

  // Update document title per active route (WCAG 2.4.2)
  useEffect(() => {
    const titles: Record<AppDestination['route'], string> = {
      home: 'Home | Vittify Web',
      analytics: 'Financial Insights | Vittify Web',
      transactions: 'Transactions | Vittify Web',
      accounts: 'Accounts & Cards | Vittify Web',
      'account-detail': 'Account Details | Vittify Web',
      'account-audit': 'Balance Audit | Vittify Web',
      budgets: 'Budgets & Plans | Vittify Web',
      shortcuts: 'Shortcuts | Vittify Web',
      settings: 'Settings | Vittify Web',
    }
    document.title = titles[destination.route] ?? 'Vittify Web'
  }, [destination.route])

  return (
    <div className="min-h-dvh bg-[var(--surface-canvas)] text-[var(--text-primary)]">
      <a
        href="#main-content"
        className="v-visually-hidden fixed top-3 left-3 z-50 rounded-[var(--radius-button)] bg-[var(--accent-primary)] px-4 py-2.5 text-sm font-bold text-[var(--text-on-accent)] no-underline"
      >
        Skip to main content
      </a>

      <div className="mx-auto flex min-h-dvh max-w-[1440px] gap-[var(--space-comfortable)] p-4 pb-24 sm:p-6 md:pb-6">
        <NavigationRail
          activeRoute={activeRoute}
          onNavigate={navigateByRouteId}
          onOpenCheatsheet={() => setCheatsheetOpen(true)}
        />

        <div className="flex min-w-0 flex-1 flex-col gap-[var(--space-comfortable)]">
          <TopHeaderBar
            deviceName={overview?.deviceName ?? 'Phone'}
            wsStatus={wsStatus}
            isRefreshing={isRefreshingOverview}
            onOpenCommandPalette={() => setPaletteOpen(true)}
            onQuickAdd={handleQuickAdd}
            onRefresh={() => void refreshOverview()}
            onDisconnect={() => void disconnect()}
          />

          <main id="main-content" tabIndex={-1} className="min-w-0 flex-1 outline-none">
            {children}
          </main>
        </div>
      </div>

      <MobileBottomBar
        activeRoute={activeRoute}
        onNavigate={navigateByRouteId}
        onQuickAdd={handleQuickAdd}
      />

      <CommandPalette
        open={paletteOpen}
        onClose={() => setPaletteOpen(false)}
        onNavigate={onNavigate}
        onOpenCheatsheet={() => setCheatsheetOpen(true)}
        onQuickAdd={handleQuickAdd}
        onDisconnect={() => void disconnect()}
      />

      <KeyboardCheatsheetModal
        open={cheatsheetOpen}
        onClose={() => setCheatsheetOpen(false)}
      />

      <TransactionEditorModal
        open={quickAddOpen}
        onClose={() => setQuickAddOpen(false)}
      />
    </div>
  )
}
