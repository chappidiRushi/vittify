import { useEffect, useMemo, useState } from 'react'
import {
  Eye,
  EyeOff,
  Home,
  Keyboard,
  Landmark,
  LogOut,
  Palette,
  PieChart,
  Receipt,
  Search,
  Zap,
  type LucideIcon,
} from 'lucide-react'
import type { AppRouteId } from '../../theme/settingsStore'
import { THEME_PRESET_LIST, type ThemeId } from '../../theme/tokens'
import { useVittifyTheme } from '../../theme/ThemeProvider'
import { KeycapHint } from '../ui/KeycapHint'
import { VittifyDialog } from './VittifyDialog'

export interface PaletteItem {
  id: string
  group: 'NAVIGATION' | 'ACTIONS' | 'THEMES'
  title: string
  subtitle: string
  icon: LucideIcon
  keycap?: string
  keywords?: string
  onSelect: () => void
}

interface CommandPaletteProps {
  open: boolean
  onClose: () => void
  onNavigate: (route: AppRouteId) => void
  onOpenCheatsheet: () => void
  onQuickAdd: () => void
  onDisconnect: () => void
}

/**
 * Figma Overlays/CommandPalette (Ctrl+K) with instant filtering and Arrow/Enter keyboard support.
 */
export function CommandPalette({
  open,
  onClose,
  onNavigate,
  onOpenCheatsheet,
  onQuickAdd,
  onDisconnect,
}: CommandPaletteProps) {
  const { settings, togglePrivacyMask, setThemeId } = useVittifyTheme()
  const [query, setQuery] = useState('')
  const [activeIndex, setActiveIndex] = useState(0)

  useEffect(() => {
    if (open) {
      setQuery('')
      setActiveIndex(0)
    }
  }, [open])

  const allItems = useMemo<PaletteItem[]>(() => {
    const nav: PaletteItem[] = [
      {
        id: 'nav-home',
        group: 'NAVIGATION',
        title: 'Home Dashboard',
        subtitle: 'Device overview, net worth & synced stats',
        icon: Home,
        keycap: 'G H',
        keywords: 'overview dashboard home',
        onSelect: () => onNavigate('home'),
      },
      {
        id: 'nav-transactions',
        group: 'NAVIGATION',
        title: 'Transactions',
        subtitle: 'Browse, filter, create & edit transactions',
        icon: Receipt,
        keycap: 'G T',
        keywords: 'expenses income ledger',
        onSelect: () => onNavigate('transactions'),
      },
      {
        id: 'nav-accounts',
        group: 'NAVIGATION',
        title: 'Accounts & Cards',
        subtitle: 'Bank balances, wallets, debit & credit cards',
        icon: Landmark,
        keycap: 'G A',
        keywords: 'bank wallets credit card',
        onSelect: () => onNavigate('accounts'),
      },
      {
        id: 'nav-budgets',
        group: 'NAVIGATION',
        title: 'Budgets & Plans',
        subtitle: 'Spending caps & upcoming subscriptions',
        icon: PieChart,
        keycap: 'G B',
        keywords: 'budgets recurring mandates',
        onSelect: () => onNavigate('budgets'),
      },
      {
        id: 'nav-shortcuts',
        group: 'NAVIGATION',
        title: 'Shortcuts & Cheatsheet',
        subtitle: 'Quick templates & keyboard chords',
        icon: Zap,
        keycap: 'G S',
        keywords: 'templates automation keys',
        onSelect: () => onNavigate('shortcuts'),
      },
      {
        id: 'nav-settings',
        group: 'NAVIGATION',
        title: 'Settings & Appearance',
        subtitle: '8 theme presets, fonts, density & phone sync',
        icon: Palette,
        keycap: 'G ,',
        keywords: 'theme dark light font density',
        onSelect: () => onNavigate('settings'),
      },
    ]

    const actions: PaletteItem[] = [
      {
        id: 'act-quick-add',
        group: 'ACTIONS',
        title: 'Quick Add Transaction',
        subtitle: 'Jump to create entry flow',
        icon: Receipt,
        keycap: 'N',
        onSelect: onQuickAdd,
      },
      {
        id: 'act-mask',
        group: 'ACTIONS',
        title: settings.privacyMask ? 'Show Amounts (Disable Mask)' : 'Hide Amounts (Privacy Mask)',
        subtitle: 'Mask sensitive monetary values across the UI',
        icon: settings.privacyMask ? Eye : EyeOff,
        keycap: 'M',
        onSelect: togglePrivacyMask,
      },
      {
        id: 'act-keys',
        group: 'ACTIONS',
        title: 'Open Keyboard Cheatsheet',
        subtitle: 'View all desktop navigation chords',
        icon: Keyboard,
        keycap: 'Shift+?',
        onSelect: onOpenCheatsheet,
      },
      {
        id: 'act-disconnect',
        group: 'ACTIONS',
        title: 'Disconnect Phone Session',
        subtitle: 'End E2EE local session & close WebSocket',
        icon: LogOut,
        onSelect: onDisconnect,
      },
    ]

    const themes: PaletteItem[] = THEME_PRESET_LIST.map((preset) => ({
      id: `theme-${preset.id}`,
      group: 'THEMES',
      title: `Switch Theme: ${preset.name}`,
      subtitle: `${preset.subtitle} · ${preset.contrastBadge}`,
      icon: Palette,
      keywords: `theme preset ${preset.scheme} ${preset.shortName}`,
      onSelect: () => setThemeId(preset.id as ThemeId),
    }))

    return [...nav, ...actions, ...themes]
  }, [onDisconnect, onNavigate, onOpenCheatsheet, onQuickAdd, setThemeId, settings.privacyMask, togglePrivacyMask])

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase()
    if (!q) return allItems.slice(0, 10)
    return allItems.filter(
      (item) =>
        item.title.toLowerCase().includes(q) ||
        item.subtitle.toLowerCase().includes(q) ||
        (item.keywords?.toLowerCase().includes(q) ?? false),
    )
  }, [allItems, query])

  useEffect(() => {
    setActiveIndex(0)
  }, [query])

  const runItem = (item: PaletteItem) => {
    onClose()
    item.onSelect()
  }

  return (
    <VittifyDialog
      open={open}
      onClose={onClose}
      hideHeader
      ariaLabel="Command Palette"
      maxWidthPx={580}
    >
      <div className="flex flex-col bg-[var(--surface-container)]">
        <div className="flex items-center gap-3 border-b border-[var(--border-hairline)] px-5 py-3.5">
          <Search className="h-[18px] w-[18px] shrink-0 text-[var(--accent-primary)]" aria-hidden="true" />
          <input
            type="search"
            autoFocus
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            onKeyDown={(e) => {
              if (e.nativeEvent.isComposing) return
              if (e.key === 'ArrowDown') {
                e.preventDefault()
                setActiveIndex((i) => (filtered.length ? (i + 1) % filtered.length : 0))
              } else if (e.key === 'ArrowUp') {
                e.preventDefault()
                setActiveIndex((i) => (filtered.length ? (i - 1 + filtered.length) % filtered.length : 0))
              } else if (e.key === 'Enter' && filtered[activeIndex]) {
                e.preventDefault()
                runItem(filtered[activeIndex])
              }
            }}
            placeholder="Search views, actions, themes..."
            aria-label="Search commands"
            autoCapitalize="none"
            autoCorrect="off"
            spellCheck={false}
            className="w-full border-0 bg-transparent text-[15px] font-medium text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus-visible:outline-none"
          />
          <KeycapHint keys="Esc" />
        </div>

        <div className="max-h-[420px] overflow-y-auto bg-[var(--surface-low)] p-3">
          {filtered.length === 0 ? (
            <p className="v-type-compact m-0 px-3 py-8 text-center text-[var(--text-muted)]">
              No matching views, actions, or themes.
            </p>
          ) : (
            <ul role="listbox" aria-label="Command results" className="m-0 flex list-none flex-col gap-1 p-0">
              {filtered.map((item, idx) => {
                const Icon = item.icon
                const isSelected = idx === activeIndex
                return (
                  <li key={item.id}>
                    <button
                      type="button"
                      role="option"
                      aria-selected={isSelected}
                      onMouseEnter={() => setActiveIndex(idx)}
                      onClick={() => runItem(item)}
                      className={[
                        'v-squircle flex min-h-13 w-full cursor-pointer items-center justify-between gap-3 rounded-[14px] border-0 px-3 py-2.5 text-left transition-colors',
                        isSelected
                          ? 'bg-[var(--surface-high)] text-[var(--text-primary)]'
                          : 'bg-transparent text-[var(--text-secondary)] hover:bg-[var(--surface-container)]',
                      ].join(' ')}
                    >
                      <div className="flex min-w-0 items-center gap-3">
                        <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-[10px] bg-[var(--surface-container)] text-[var(--accent-primary)]">
                          <Icon className="h-4 w-4" aria-hidden="true" />
                        </div>
                        <div className="min-w-0">
                          <p className="v-type-title-row m-0 truncate text-[var(--text-primary)]">
                            {item.title}
                          </p>
                          <p className="v-type-caption m-0 truncate text-[var(--text-muted)]">
                            {item.subtitle}
                          </p>
                        </div>
                      </div>
                      {item.keycap && <KeycapHint keys={item.keycap} />}
                    </button>
                  </li>
                )
              })}
            </ul>
          )}
        </div>
      </div>
    </VittifyDialog>
  )
}
