import { Home, Landmark, Plus, Receipt, Settings } from 'lucide-react'
import type { AppRouteId } from '../../theme/settingsStore'

interface MobileBottomBarProps {
  activeRoute: AppRouteId
  onNavigate: (route: AppRouteId) => void
  onQuickAdd: () => void
}

const MOBILE_ITEMS: Array<{ id: AppRouteId; label: string; icon: typeof Home }> = [
  { id: 'home', label: 'Home', icon: Home },
  { id: 'transactions', label: 'Transactions', icon: Receipt },
  { id: 'accounts', label: 'Accounts & Cards', icon: Landmark },
  { id: 'settings', label: 'Settings', icon: Settings },
]

/**
 * Figma AppShell/MobileBottomBar (9:232) — 48x48 accessible touch targets + Quick Add mint button.
 */
export function MobileBottomBar({ activeRoute, onNavigate, onQuickAdd }: MobileBottomBarProps) {
  return (
    <nav
      aria-label="Mobile navigation"
      className="v-squircle fixed inset-x-4 bottom-3 z-40 flex h-[68px] items-center justify-between rounded-[var(--radius-large)] border border-[var(--border-hairline)] bg-[var(--surface-container)] px-3.5 shadow-[var(--shadow-modal)] md:hidden"
    >
      {MOBILE_ITEMS.map((item) => {
        const Icon = item.icon
        const active = activeRoute === item.id
        return (
          <button
            key={item.id}
            type="button"
            aria-label={item.label}
            aria-current={active ? 'page' : undefined}
            onClick={() => onNavigate(item.id)}
            className={[
              'v-tactile v-squircle flex h-12 w-12 cursor-pointer items-center justify-center rounded-[var(--radius-button)] border-0 transition-colors',
              active
                ? 'bg-[var(--accent-primary)] text-[var(--text-on-accent)]'
                : 'bg-transparent text-[var(--text-secondary)] hover:bg-[var(--surface-high)]',
            ].join(' ')}
          >
            <Icon className="h-[19px] w-[19px]" aria-hidden="true" />
          </button>
        )
      })}

      <button
        type="button"
        aria-label="Quick Add transaction"
        onClick={onQuickAdd}
        className="v-tactile v-squircle flex h-12 w-12 cursor-pointer items-center justify-center rounded-[var(--radius-button)] border-0 bg-[var(--financial-income)] text-[var(--text-on-accent)]"
      >
        <Plus className="h-5 w-5" aria-hidden="true" />
      </button>
    </nav>
  )
}
