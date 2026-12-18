import {
  BarChart3,
  Home,
  Landmark,
  PanelLeftClose,
  PanelLeftOpen,
  PieChart,
  Receipt,
  Settings,
  Zap,
  type LucideIcon,
} from 'lucide-react'
import type { AppRouteId } from '../../theme/settingsStore'
import { useVittifyTheme } from '../../theme/ThemeProvider'
import { KeycapHint } from '../ui/KeycapHint'
import { VittifyMark } from '../ui/VittifyMark'

export interface NavItemConfig {
  id: AppRouteId
  label: string
  shortLabel: string
  chord: string
  icon: LucideIcon
}

export const APP_NAV_ITEMS: NavItemConfig[] = [
  { id: 'home', label: 'Home', shortLabel: 'Home', chord: 'G H', icon: Home },
  { id: 'analytics', label: 'Insights', shortLabel: 'Insights', chord: 'G I', icon: BarChart3 },
  { id: 'transactions', label: 'Transactions', shortLabel: 'Ledger', chord: 'G T', icon: Receipt },
  { id: 'accounts', label: 'Accounts & Cards', shortLabel: 'Accounts', chord: 'G A', icon: Landmark },
  { id: 'budgets', label: 'Budgets & Plans', shortLabel: 'Budgets', chord: 'G B', icon: PieChart },
  { id: 'shortcuts', label: 'Shortcuts', shortLabel: 'Keys', chord: 'G S', icon: Zap },
  { id: 'settings', label: 'Settings', shortLabel: 'Settings', chord: 'G ,', icon: Settings },
]

interface NavigationRailProps {
  activeRoute: AppRouteId
  onNavigate: (route: AppRouteId) => void
  onOpenCheatsheet: () => void
}

/**
 * Figma AppShell/NavigationRail (Expanded 240px / Collapsed 76px).
 */
export function NavigationRail({
  activeRoute,
  onNavigate,
  onOpenCheatsheet,
}: NavigationRailProps) {
  const { settings, activePreset, toggleRailCollapsed } = useVittifyTheme()
  const collapsed = settings.railCollapsed

  return (
    <aside
      aria-label="Workspace sidebar"
      className={[
        'v-squircle hidden shrink-0 flex-col justify-between rounded-[var(--radius-platter)] border border-[var(--border-hairline)] bg-[var(--surface-low)] transition-[width] duration-200 md:sticky md:top-6 md:flex md:h-[calc(100dvh-3rem)]',
        collapsed ? 'w-[var(--size-rail-collapsed)] items-center px-2 py-5' : 'w-[var(--size-rail-expanded)] px-3.5 py-5',
      ].join(' ')}
    >
      <div className={`flex flex-col gap-4 ${collapsed ? 'items-center w-full' : ''}`}>
        <div
          className={`flex items-center ${collapsed ? 'flex-col gap-2' : 'justify-between px-2'}`}
        >
          <div className="flex items-center gap-2.5">
            <VittifyMark size={28} />
            {!collapsed && (
              <span className="v-type-title-card font-extrabold tracking-tight text-[var(--text-primary)]">
                Vittify Web
              </span>
            )}
          </div>

          <button
            type="button"
            onClick={toggleRailCollapsed}
            aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            aria-expanded={!collapsed}
            className="v-tactile inline-flex h-10 w-10 cursor-pointer items-center justify-center rounded-[12px] border-0 bg-transparent text-[var(--text-secondary)] hover:bg-[var(--surface-high)] hover:text-[var(--text-primary)]"
          >
            {collapsed ? (
              <PanelLeftOpen className="h-4 w-4" aria-hidden="true" />
            ) : (
              <PanelLeftClose className="h-4 w-4" aria-hidden="true" />
            )}
          </button>
        </div>

        <nav aria-label="Primary navigation" className={`flex flex-col gap-1.5 ${collapsed ? 'items-center' : 'w-full'}`}>
          {APP_NAV_ITEMS.map((item) => {
            const Icon = item.icon
            const active = activeRoute === item.id

            return (
              <button
                key={item.id}
                type="button"
                aria-current={active ? 'page' : undefined}
                aria-label={collapsed ? item.label : undefined}
                title={collapsed ? `${item.label} (${item.chord})` : undefined}
                onClick={() => onNavigate(item.id)}
                className={[
                  'v-tactile v-squircle flex cursor-pointer items-center border-0 transition-colors',
                  collapsed
                    ? 'h-12 w-12 justify-center rounded-[var(--radius-button)]'
                    : 'min-h-11 w-full justify-between gap-2.5 rounded-[var(--radius-button)] px-3',
                  active
                    ? 'bg-[var(--accent-primary)] font-bold text-[var(--text-on-accent)]'
                    : collapsed
                      ? 'bg-[var(--surface-container)] text-[var(--text-secondary)] hover:bg-[var(--surface-high)] hover:text-[var(--text-primary)]'
                      : 'bg-transparent font-medium text-[var(--text-secondary)] hover:bg-[var(--surface-container)] hover:text-[var(--text-primary)]',
                ].join(' ')}
              >
                <span className="flex min-w-0 items-center gap-2.5">
                  <Icon className="h-[18px] w-[18px] shrink-0" aria-hidden="true" />
                  {!collapsed && <span className="truncate text-[13px]">{item.label}</span>}
                </span>
                {!collapsed && <KeycapHint keys={item.chord} inverted={active} />}
              </button>
            )
          })}
        </nav>
      </div>

      {!collapsed ? (
        <button
          type="button"
          onClick={onOpenCheatsheet}
          className="v-tactile v-squircle flex w-full cursor-pointer flex-col gap-1 rounded-[var(--radius-input)] border border-[var(--border-hairline)] bg-[var(--surface-container)] p-3 text-left hover:bg-[var(--surface-high)]"
        >
          <span className="v-type-pill text-[var(--financial-income)]">
            {settings.syncPhoneTheme ? 'Theme: Phone Sync Ready' : 'Theme: Web Override'}
          </span>
          <span className="v-type-caption text-[var(--text-muted)]">
            {activePreset.shortName} · Shift+? for shortcuts
          </span>
        </button>
      ) : (
        <button
          type="button"
          onClick={onOpenCheatsheet}
          aria-label="Open keyboard shortcuts"
          title="Keyboard shortcuts (Shift+?)"
          className="v-tactile flex h-11 w-11 cursor-pointer items-center justify-center rounded-[14px] border border-[var(--border-hairline)] bg-[var(--surface-container)] font-mono text-xs font-bold text-[var(--text-secondary)] hover:bg-[var(--surface-high)]"
        >
          ?
        </button>
      )}
    </aside>
  )
}
