import {
  ArrowRight,
  CreditCard,
  Keyboard,
  Landmark,
  Palette,
  Receipt,
  ShieldCheck,
  Smartphone,
  Wifi,
} from 'lucide-react'
import { useCompanion } from '../state/CompanionProvider'
import type { AppRouteId } from '../theme/settingsStore'
import { useVittifyTheme } from '../theme/ThemeProvider'
import { CategoryBadge } from '../components/financial/CategoryBadge'
import { MoneyText } from '../components/financial/MoneyText'
import { KeycapHint } from '../components/ui/KeycapHint'
import { SkeletonBlock } from '../components/ui/Skeleton'
import { StatusPill } from '../components/ui/StatusPill'
import { SurfaceCard } from '../components/ui/SurfaceCard'
import { VittifyButton } from '../components/ui/VittifyButton'

interface HomePageProps {
  onNavigate: (route: AppRouteId) => void
}

/**
 * Rewritten Home Dashboard (Tactile M3 Bento) using verified device overview state.
 */
export function HomePage({ onNavigate }: HomePageProps) {
  const { overview, wsStatus, baseUrl, isRefreshingOverview } = useCompanion()
  const { activePreset } = useVittifyTheme()

  const currency = overview?.primaryCurrency ?? 'INR'
  const showSkeleton = !overview && isRefreshingOverview

  return (
    <div className="space-y-[var(--space-comfortable)]">
      {/* Row 1: Connected Device Summary + Quick Navigation */}
      <div className="grid gap-[var(--space-comfortable)] lg:grid-cols-12">
        <SurfaceCard
          variant="low"
          elevation="subtle"
          radius="platter"
          padding="comfortable"
          livePulse={wsStatus === 'live'}
          className="space-y-4 lg:col-span-7"
        >
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="v-type-keycap uppercase tracking-wider text-[var(--text-muted)]">
              CONNECTED PHONE OVERVIEW
            </span>
            <StatusPill
              icon={ShieldCheck}
              label={`E2E Encrypted · ${currency}`}
              tone="lavender"
            />
          </div>

          {showSkeleton ? (
            <div className="space-y-3">
              <SkeletonBlock className="h-9 w-56" />
              <SkeletonBlock className="h-16 w-full" />
            </div>
          ) : (
            <>
              <div className="flex flex-wrap items-end justify-between gap-4">
                <div>
                  <h1 className="v-type-h1 m-0 text-[var(--text-primary)]">
                    {overview?.deviceName ?? 'Connected Phone'}
                  </h1>
                  <p className="v-type-compact m-0 mt-1 text-[var(--text-secondary)]">
                    Local session at <span className="font-mono text-[var(--text-primary)]">{baseUrl}</span>
                  </p>
                </div>

                <div className="flex flex-col items-start sm:items-end">
                  <span className="v-type-caption uppercase text-[var(--text-muted)]">
                    Ledger Sample Format
                  </span>
                  <MoneyText amount="0.00" currency={currency} tone="neutral" size="row" />
                </div>
              </div>

              <div className="grid gap-[var(--space-compact)] sm:grid-cols-3">
                <button
                  type="button"
                  onClick={() => onNavigate('accounts')}
                  className="v-tactile v-squircle flex cursor-pointer flex-col gap-1.5 rounded-[var(--radius-input)] border border-[var(--border-hairline)] bg-[var(--surface-container)] p-3.5 text-left hover:bg-[var(--surface-high)]"
                >
                  <span className="v-type-caption uppercase text-[var(--text-muted)]">
                    Bank Accounts
                  </span>
                  <span className="v-type-h2 font-mono tabular-nums text-[var(--financial-investment)]">
                    {overview?.accountCount ?? 0}
                  </span>
                </button>

                <button
                  type="button"
                  onClick={() => onNavigate('accounts')}
                  className="v-tactile v-squircle flex cursor-pointer flex-col gap-1.5 rounded-[var(--radius-input)] border border-[var(--border-hairline)] bg-[var(--surface-container)] p-3.5 text-left hover:bg-[var(--surface-high)]"
                >
                  <span className="v-type-caption uppercase text-[var(--text-muted)]">
                    Active Cards
                  </span>
                  <span className="v-type-h2 font-mono tabular-nums text-[var(--accent-primary)]">
                    {overview?.cardCount ?? 0}
                  </span>
                </button>

                <button
                  type="button"
                  onClick={() => onNavigate('transactions')}
                  className="v-tactile v-squircle flex cursor-pointer flex-col gap-1.5 rounded-[var(--radius-input)] border border-[var(--border-hairline)] bg-[var(--surface-container)] p-3.5 text-left hover:bg-[var(--surface-high)]"
                >
                  <span className="v-type-caption uppercase text-[var(--text-muted)]">
                    Transactions
                  </span>
                  <span className="v-type-h2 font-mono tabular-nums text-[var(--financial-expense)]">
                    {overview?.transactionCount ?? 0}
                  </span>
                </button>
              </div>
            </>
          )}
        </SurfaceCard>

        <SurfaceCard
          variant="low"
          elevation="subtle"
          radius="platter"
          padding="comfortable"
          className="flex flex-col justify-between gap-4 lg:col-span-5"
        >
          <div className="space-y-1.5">
            <div className="flex items-center justify-between gap-2">
              <span className="v-type-keycap uppercase tracking-wider text-[var(--text-muted)]">
                FOUNDATION & THEME
              </span>
              <StatusPill icon={Palette} label={activePreset.shortName} tone="teal" />
            </div>
            <h2 className="v-type-h2 m-0 text-[var(--text-primary)]">Ready for CRUD Workspace</h2>
            <p className="v-type-compact m-0 text-[var(--text-secondary)]">
              Design tokens, all 8 themes, typography pairings, and reusable M3 Expressive components are active on this device.
            </p>
          </div>

          <div className="grid grid-cols-3 gap-2.5">
            <button
              type="button"
              onClick={() => onNavigate('transactions')}
              className="v-tactile v-squircle flex min-h-20 cursor-pointer flex-col justify-between rounded-[var(--radius-input)] border border-[var(--border-hairline)] bg-[var(--surface-container)] p-3 text-left hover:bg-[var(--surface-high)]"
            >
              <Receipt className="h-4 w-4 text-[var(--financial-expense)]" aria-hidden="true" />
              <div>
                <span className="v-type-pill block text-[var(--text-primary)]">Ledger</span>
                <KeycapHint keys="G T" className="mt-1" />
              </div>
            </button>

            <button
              type="button"
              onClick={() => onNavigate('accounts')}
              className="v-tactile v-squircle flex min-h-20 cursor-pointer flex-col justify-between rounded-[var(--radius-input)] border border-[var(--border-hairline)] bg-[var(--surface-container)] p-3 text-left hover:bg-[var(--surface-high)]"
            >
              <Landmark className="h-4 w-4 text-[var(--financial-investment)]" aria-hidden="true" />
              <div>
                <span className="v-type-pill block text-[var(--text-primary)]">Accounts</span>
                <KeycapHint keys="G A" className="mt-1" />
              </div>
            </button>

            <button
              type="button"
              onClick={() => onNavigate('settings')}
              className="v-tactile v-squircle flex min-h-20 cursor-pointer flex-col justify-between rounded-[var(--radius-input)] border border-[var(--border-hairline)] bg-[var(--surface-container)] p-3 text-left hover:bg-[var(--surface-high)]"
            >
              <Palette className="h-4 w-4 text-[var(--accent-primary)]" aria-hidden="true" />
              <div>
                <span className="v-type-pill block text-[var(--text-primary)]">Themes</span>
                <KeycapHint keys="G ," className="mt-1" />
              </div>
            </button>
          </div>
        </SurfaceCard>
      </div>

      {/* Row 2: Phase-1 Entry Cards */}
      <div className="grid gap-[var(--space-comfortable)] lg:grid-cols-2">
        <SurfaceCard variant="low" radius="platter" padding="comfortable" className="space-y-4">
          <div className="flex items-center justify-between gap-3">
            <div className="flex items-center gap-3">
              <CategoryBadge icon={CreditCard} tone="cyan" />
              <div>
                <h2 className="v-type-title-card m-0 text-[var(--text-primary)]">
                  Bank Accounts &amp; Cards
                </h2>
                <p className="v-type-caption m-0 text-[var(--text-secondary)]">
                  {overview?.accountCount ?? 0} accounts · {overview?.cardCount ?? 0} cards synced on phone
                </p>
              </div>
            </div>
            <VittifyButton
              variant="tonal"
              size="compact"
              icon={ArrowRight}
              onClick={() => onNavigate('accounts')}
            >
              Open
            </VittifyButton>
          </div>
        </SurfaceCard>

        <SurfaceCard variant="low" radius="platter" padding="comfortable" className="space-y-4">
          <div className="flex items-center justify-between gap-3">
            <div className="flex items-center gap-3">
              <CategoryBadge icon={Keyboard} tone="purple" />
              <div>
                <h2 className="v-type-title-card m-0 text-[var(--text-primary)]">
                  Keyboard-First Navigation
                </h2>
                <p className="v-type-caption m-0 text-[var(--text-secondary)]">
                  Press Ctrl+K for command search or Shift+? for the shortcut sheet
                </p>
              </div>
            </div>
            <VittifyButton
              variant="tonal"
              size="compact"
              icon={ArrowRight}
              onClick={() => onNavigate('shortcuts')}
            >
              Keys
            </VittifyButton>
          </div>
        </SurfaceCard>
      </div>

      <SurfaceCard
        variant="container"
        radius="large"
        padding="standard"
        className="flex flex-wrap items-center justify-between gap-3"
      >
        <div className="flex items-center gap-3">
          <Smartphone className="h-5 w-5 shrink-0 text-[var(--financial-income)]" aria-hidden="true" />
          <p className="v-type-compact m-0 text-[var(--text-secondary)]">
            Connected directly over local Wi-Fi (<span className="font-mono text-[var(--text-primary)]">AES-256-GCM</span>). Next step wires Account, Card, and Transaction CRUD endpoints.
          </p>
        </div>
        <StatusPill
          icon={Wifi}
          label={wsStatus === 'live' ? 'Channel Live' : wsStatus}
          tone={wsStatus === 'live' ? 'mint' : 'amber'}
        />
      </SurfaceCard>
    </div>
  )
}
