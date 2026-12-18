import { useEffect, useMemo, useState } from 'react'
import {
  BarChart3,
  CreditCard,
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
import { useQuery } from '@tanstack/react-query'
import { useCompanion } from '../../state/CompanionProvider'
import type { AppDestination } from '../../navigation/router'
import { THEME_PRESET_LIST, type ThemeId } from '../../theme/tokens'
import { useVittifyTheme } from '../../theme/ThemeProvider'
import { resolveBankVisual } from '../../utils/bankVisuals'
import { resolveCategoryVisual } from '../../utils/categoryVisuals'
import { formatMoneyParts } from '../../utils/money'
import { KeycapHint } from '../ui/KeycapHint'
import { VittifyDialog } from './VittifyDialog'

export interface PaletteItem {
  id: string
  group: string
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
  onNavigate: (dest: AppDestination) => void
  onOpenCheatsheet: () => void
  onQuickAdd: () => void
  onDisconnect: () => void
}

/**
 * Figma Overlays/CommandPalette (Ctrl+K) with instant filtering, live phone Global Search,
 * and Arrow/Enter keyboard support.
 */
export function CommandPalette({
  open,
  onClose,
  onNavigate,
  onOpenCheatsheet,
  onQuickAdd,
  onDisconnect,
}: CommandPaletteProps) {
  const { api } = useCompanion()
  const { settings, togglePrivacyMask, setThemeId } = useVittifyTheme()
  const [query, setQuery] = useState('')
  const [debouncedQuery, setDebouncedQuery] = useState('')
  const [activeIndex, setActiveIndex] = useState(0)

  useEffect(() => {
    if (open) {
      setQuery('')
      setDebouncedQuery('')
      setActiveIndex(0)
    }
  }, [open])

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebouncedQuery(query.trim())
    }, 180)
    return () => window.clearTimeout(timer)
  }, [query])

  const remoteSearchQuery = useQuery({
    queryKey: ['companion', 'globalSearch', debouncedQuery],
    queryFn: () => api.globalSearch(debouncedQuery),
    enabled: open && debouncedQuery.length >= 2,
    staleTime: 10_000,
  })

  const staticItems = useMemo<PaletteItem[]>(() => {
    const nav: PaletteItem[] = [
      {
        id: 'nav-home',
        group: 'NAVIGATION',
        title: 'Home Dashboard',
        subtitle: 'Net worth, 7-day spend pulse & quick add',
        icon: Home,
        keycap: 'G H',
        keywords: 'overview dashboard home',
        onSelect: () => onNavigate({ route: 'home' }),
      },
      {
        id: 'nav-analytics',
        group: 'NAVIGATION',
        title: 'Financial Insights & Breakdown',
        subtitle: 'Spending, income, category donut, cashflow & merchants',
        icon: BarChart3,
        keycap: 'G I',
        keywords: 'analytics insights breakdown net worth categories charts graphs',
        onSelect: () => onNavigate({ route: 'analytics' }),
      },
      {
        id: 'nav-transactions',
        group: 'NAVIGATION',
        title: 'Transactions Ledger',
        subtitle: 'Card-list ledger, bulk edit & CSV export',
        icon: Receipt,
        keycap: 'G T',
        keywords: 'expenses income ledger transactions',
        onSelect: () => onNavigate({ route: 'transactions' }),
      },
      {
        id: 'nav-accounts',
        group: 'NAVIGATION',
        title: 'Accounts & Cards',
        subtitle: 'Bank balances, wallets, debit & credit cards',
        icon: Landmark,
        keycap: 'G A',
        keywords: 'bank wallets credit debit card',
        onSelect: () => onNavigate({ route: 'accounts' }),
      },
      {
        id: 'nav-budgets',
        group: 'NAVIGATION',
        title: 'Budgets & Subscriptions',
        subtitle: 'Category caps, upcoming mandates & categories',
        icon: PieChart,
        keycap: 'G B',
        keywords: 'budgets recurring mandates categories',
        onSelect: () => onNavigate({ route: 'budgets' }),
      },
      {
        id: 'nav-shortcuts',
        group: 'NAVIGATION',
        title: 'Shortcuts & Cheatsheet',
        subtitle: 'In-app quick shortcuts & keyboard chords',
        icon: Zap,
        keycap: 'G S',
        keywords: 'shortcuts navigation keys',
        onSelect: () => onNavigate({ route: 'shortcuts' }),
      },
      {
        id: 'nav-settings',
        group: 'NAVIGATION',
        title: 'Settings & Appearance',
        subtitle: 'Phone theme sync, 8 presets, fonts & density',
        icon: Palette,
        keycap: 'G ,',
        keywords: 'theme dark light font density sync',
        onSelect: () => onNavigate({ route: 'settings' }),
      },
    ]

    const actions: PaletteItem[] = [
      {
        id: 'act-quick-add',
        group: 'ACTIONS',
        title: 'Add Transaction',
        subtitle: 'Open New Transaction modal with NLP auto-fill',
        icon: Receipt,
        keycap: 'Alt+N',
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
    const localMatches = !q
      ? staticItems.slice(0, 10)
      : staticItems.filter(
          (item) =>
            item.title.toLowerCase().includes(q) ||
            item.subtitle.toLowerCase().includes(q) ||
            (item.keywords?.toLowerCase().includes(q) ?? false),
        )

    const remote = remoteSearchQuery.data
    if (!remote || debouncedQuery.length < 2) {
      return localMatches
    }

    const remoteItems: PaletteItem[] = [
      ...remote.accounts.map((acc) => {
        const parts = formatMoneyParts(acc.balance, acc.currency, 'neutral', settings.privacyMask)
        const bankVisual = resolveBankVisual(acc.bankName, {
          isCreditCard: acc.isCreditCard,
          isWallet: acc.isWallet,
          iconName: acc.iconName,
        })
        return {
          id: `remote-acc-${acc.id}`,
          group: 'ACCOUNTS',
          title: `${acc.accountName || acc.bankName} ••${acc.accountLast4}`,
          subtitle: `${parts.symbol}${parts.major}${parts.minor} · ${acc.isCreditCard ? 'Credit Card' : acc.isWallet ? 'Wallet' : 'Bank Account'}`,
          icon: bankVisual.icon,
          keycap: 'Open',
          onSelect: () => onNavigate({ route: 'account-detail', targetType: 'account', targetId: acc.id }),
        }
      }),
      ...remote.cards.map((card) => ({
        id: `remote-card-${card.id}`,
        group: 'CARDS',
        title: `${card.nickname || card.bankName} ••${card.cardLast4}`,
        subtitle: `${card.cardType} card · ${card.isActive ? 'Active' : 'Paused'}`,
        icon: CreditCard,
        keycap: 'Open',
        onSelect: () => onNavigate({ route: 'account-detail', targetType: 'card', targetId: String(card.id) }),
      })),
      ...remote.transactions.map((tx) => {
        const parts = formatMoneyParts(tx.amount, tx.currency, 'neutral', settings.privacyMask)
        const catVisual = resolveCategoryVisual(tx.category, tx.transactionType, {
          subcategory: tx.subcategory,
          merchantName: tx.merchantName,
        })
        return {
          id: `remote-tx-${tx.id}`,
          group: 'TRANSACTIONS',
          title: tx.merchantName,
          subtitle: `${tx.dateTimeIso.slice(0, 10)} · ${tx.category}${tx.subcategory ? ` / ${tx.subcategory}` : ''} · ${parts.symbol}${parts.major}${parts.minor}`,
          icon: catVisual.icon,
          keycap: 'Edit',
          onSelect: () => onNavigate({ route: 'transactions', editTxId: tx.id }),
        }
      }),
      ...remote.budgets.map((b) => ({
        id: `remote-budget-${b.id}`,
        group: 'BUDGETS',
        title: b.name,
        subtitle: `${b.spent} / ${b.amount} ${b.currency} (${Math.round(b.percentUsed * 100)}%)`,
        icon: PieChart,
        keycap: 'G B',
        onSelect: () => onNavigate({ route: 'budgets' }),
      })),
    ]

    return [...remoteItems, ...localMatches].slice(0, 14)
  }, [
    debouncedQuery.length,
    onNavigate,
    query,
    remoteSearchQuery.data,
    settings.privacyMask,
    staticItems,
  ])

  useEffect(() => {
    setActiveIndex(0)
  }, [query, remoteSearchQuery.data])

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
            placeholder="Search transactions, accounts, actions, themes..."
            aria-label="Search commands and phone records"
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
              No matching records, actions, or themes.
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
                          <div className="flex items-center gap-2">
                            <p className="v-type-title-row m-0 truncate text-[var(--text-primary)]">
                              {item.title}
                            </p>
                            <span className="v-type-keycap shrink-0 text-[10px] text-[var(--text-muted)]">
                              {item.group}
                            </span>
                          </div>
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
