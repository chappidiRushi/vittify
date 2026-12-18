import { Eye, EyeOff, LogOut, Plus, RefreshCw, Search, Wifi } from 'lucide-react'
import { useVittifyTheme } from '../../theme/ThemeProvider'
import type { WsStatus } from '../../types/companion'
import { KeycapHint } from '../ui/KeycapHint'
import { StatusPill, type StatusTone } from '../ui/StatusPill'
import { VittifyButton } from '../ui/VittifyButton'
import { VittifyMark } from '../ui/VittifyMark'

interface TopHeaderBarProps {
  deviceName: string
  wsStatus: WsStatus
  isRefreshing: boolean
  onOpenCommandPalette: () => void
  onQuickAdd: () => void
  onRefresh: () => void
  onDisconnect: () => void
}

function mapWsBadge(wsStatus: WsStatus, deviceName: string): { label: string; tone: StatusTone; live: boolean } {
  switch (wsStatus) {
    case 'live':
      return { label: `Live Sync · ${deviceName}`, tone: 'mint', live: true }
    case 'connecting':
      return { label: `Connecting · ${deviceName}`, tone: 'lavender', live: false }
    case 'reconnecting':
      return { label: `Reconnecting · ${deviceName}`, tone: 'amber', live: false }
    default:
      return { label: 'Offline', tone: 'neutral', live: false }
  }
}

/**
 * Figma AppShell/TopHeaderBar (9:85) + Mobile Header (11:320).
 */
export function TopHeaderBar({
  deviceName,
  wsStatus,
  isRefreshing,
  onOpenCommandPalette,
  onQuickAdd,
  onRefresh,
  onDisconnect,
}: TopHeaderBarProps) {
  const { settings, togglePrivacyMask } = useVittifyTheme()
  const ws = mapWsBadge(wsStatus, deviceName)

  return (
    <header className="v-squircle flex min-h-[72px] flex-wrap items-center justify-between gap-3 rounded-[var(--radius-large)] border border-[var(--border-hairline)] bg-[var(--surface-low)] px-4 py-3 sm:px-5">
      {/* Mobile Brand + Search */}
      <div className="flex min-w-0 flex-1 items-center gap-3">
        <div className="flex items-center gap-2 md:hidden">
          <VittifyMark size={28} />
          <span className="v-type-title-card font-extrabold text-[var(--text-primary)]">
            Vittify Web
          </span>
        </div>

        <button
          type="button"
          onClick={onOpenCommandPalette}
          className="v-tactile v-squircle ml-auto flex min-h-11 w-auto cursor-pointer items-center justify-between gap-3 rounded-[var(--radius-input)] border border-[var(--border-hairline)] bg-[var(--surface-high)] px-3.5 text-left text-[var(--text-muted)] hover:text-[var(--text-primary)] md:ml-0 md:w-full md:max-w-[380px]"
        >
          <span className="flex min-w-0 items-center gap-2">
            <Search className="h-4 w-4 shrink-0 text-[var(--accent-primary)] md:text-[var(--text-muted)]" aria-hidden="true" />
            <span className="truncate text-[13px] md:hidden">Search</span>
            <span className="hidden truncate text-[13px] md:inline">
              Search views, actions, themes...
            </span>
          </span>
          <KeycapHint keys="Ctrl+K" className="hidden sm:inline-flex" />
        </button>
      </div>

      {/* Status + Controls */}
      <div className="flex flex-wrap items-center gap-2">
        <StatusPill icon={Wifi} label={ws.label} tone={ws.tone} live={ws.live} />

        <button
          type="button"
          aria-pressed={settings.privacyMask}
          onClick={togglePrivacyMask}
          title="Toggle privacy mask (M)"
          className={[
            'v-tactile v-squircle inline-flex min-h-11 cursor-pointer items-center gap-1.5 rounded-[var(--radius-button)] border px-3 text-xs font-semibold transition-colors',
            settings.privacyMask
              ? 'border-[var(--accent-primary)] bg-[color-mix(in_oklab,var(--accent-primary)_16%,var(--surface-high))] text-[var(--accent-primary)]'
              : 'border-transparent bg-[var(--surface-high)] text-[var(--text-primary)] hover:bg-[var(--surface-highest)]',
          ].join(' ')}
        >
          {settings.privacyMask ? (
            <EyeOff className="h-3.5 w-3.5" aria-hidden="true" />
          ) : (
            <Eye className="h-3.5 w-3.5" aria-hidden="true" />
          )}
          <span>{settings.privacyMask ? 'Masked' : 'Mask'}</span>
          <KeycapHint keys="M" className="hidden lg:inline-flex" />
        </button>

        <button
          type="button"
          onClick={onRefresh}
          disabled={isRefreshing}
          aria-label="Refresh overview"
          title="Refresh overview"
          className="v-tactile v-squircle inline-flex h-11 w-11 cursor-pointer items-center justify-center rounded-[var(--radius-button)] border-0 bg-[var(--surface-high)] text-[var(--text-primary)] hover:bg-[var(--surface-highest)] disabled:opacity-50"
        >
          <RefreshCw className={`h-4 w-4 ${isRefreshing ? 'animate-spin' : ''}`} aria-hidden="true" />
        </button>

        <VittifyButton
          variant="primary"
          size="compact"
          icon={Plus}
          trailingKeycap="Alt+N"
          title="Add Transaction globally from anywhere (N or Alt+N)"
          onClick={onQuickAdd}
          className="hidden min-h-11 sm:inline-flex"
        >
          Add Transaction
        </VittifyButton>

        <button
          type="button"
          onClick={onDisconnect}
          aria-label="Disconnect session"
          title="Disconnect phone session"
          className="v-tactile v-squircle inline-flex h-11 cursor-pointer items-center gap-1.5 rounded-[var(--radius-button)] border-0 bg-[color-mix(in_oklab,var(--financial-expense)_16%,transparent)] px-3 text-xs font-bold text-[var(--financial-expense)] hover:bg-[color-mix(in_oklab,var(--financial-expense)_24%,transparent)]"
        >
          <LogOut className="h-4 w-4" aria-hidden="true" />
          <span className="hidden xl:inline">Disconnect</span>
        </button>
      </div>
    </header>
  )
}
