import { useCallback, useEffect, useState, type ReactNode } from 'react'
import { useCompanion } from '../../state/CompanionProvider'
import type { AppRouteId } from '../../theme/settingsStore'
import { useVittifyTheme } from '../../theme/ThemeProvider'
import { useGlobalShortcuts } from '../../utils/shortcuts'
import { CommandPalette } from '../overlays/CommandPalette'
import { KeyboardCheatsheetModal } from '../overlays/KeyboardCheatsheetModal'
import { useToast } from '../overlays/ToastHost'
import { MobileBottomBar } from './MobileBottomBar'
import { NavigationRail } from './NavigationRail'
import { TopHeaderBar } from './TopHeaderBar'

interface AppShellProps {
  activeRoute: AppRouteId
  onNavigate: (route: AppRouteId) => void
  children: ReactNode
}

/**
 * Adaptive Material 3 Expressive workspace shell:
 * - Desktop: Expanded 240px or Collapsed 76px NavigationRail + TopHeaderBar
 * - Mobile (<768px): Compact Header + Floating MobileBottomBar
 * - Global keyboard shortcuts: Ctrl+K, Shift+?, N, M, G+H/T/A/B/S/,, Esc
 */
export function AppShell({ activeRoute, onNavigate, children }: AppShellProps) {
  const { overview, wsStatus, isRefreshingOverview, refreshOverview, disconnect } = useCompanion()
  const { settings, togglePrivacyMask } = useVittifyTheme()
  const { showToast } = useToast()

  const [paletteOpen, setPaletteOpen] = useState(false)
  const [cheatsheetOpen, setCheatsheetOpen] = useState(false)

  const handleQuickAdd = useCallback(() => {
    onNavigate('transactions')
    showToast({
      message: 'Transactions CRUD will open Quick Add here once endpoints are wired.',
      tone: 'lavender',
    })
  }, [onNavigate, showToast])

  const handleToggleMask = useCallback(() => {
    togglePrivacyMask()
    showToast({
      message: settings.privacyMask ? 'Amounts revealed' : 'Privacy mask enabled',
      tone: 'neutral',
      durationMs: 2200,
    })
  }, [settings.privacyMask, showToast, togglePrivacyMask])

  useGlobalShortcuts({
    enabled: !paletteOpen && !cheatsheetOpen,
    onOpenCommandPalette: () => setPaletteOpen(true),
    onOpenCheatsheet: () => setCheatsheetOpen(true),
    onToggleMask: handleToggleMask,
    onQuickAdd: handleQuickAdd,
    onNavigate,
  })

  // Update document title per active route (WCAG 2.4.2)
  useEffect(() => {
    const titles: Record<AppRouteId, string> = {
      home: 'Home | Vittify Web',
      transactions: 'Transactions | Vittify Web',
      accounts: 'Accounts & Cards | Vittify Web',
      budgets: 'Budgets & Plans | Vittify Web',
      shortcuts: 'Shortcuts | Vittify Web',
      settings: 'Settings | Vittify Web',
    }
    document.title = titles[activeRoute] ?? 'Vittify Web'
  }, [activeRoute])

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
          onNavigate={onNavigate}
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
        onNavigate={onNavigate}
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
    </div>
  )
}
