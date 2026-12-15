import { ArrowRight, CreditCard, Landmark } from 'lucide-react'
import { useCompanion } from '../state/CompanionProvider'
import type { AppRouteId } from '../theme/settingsStore'
import { CategoryBadge } from '../components/financial/CategoryBadge'
import { EmptyState } from '../components/ui/EmptyState'
import { KeycapHint } from '../components/ui/KeycapHint'
import { StatusPill } from '../components/ui/StatusPill'
import { SurfaceCard } from '../components/ui/SurfaceCard'
import { VittifyButton } from '../components/ui/VittifyButton'

interface AccountsPageProps {
  onNavigate: (route: AppRouteId) => void
}

/**
 * Figma Page / Accounts & Cards foundation view ready for /api/v1/accounts & /api/v1/cards CRUD.
 */
export function AccountsPage({ onNavigate }: AccountsPageProps) {
  const { overview } = useCompanion()

  return (
    <div className="space-y-[var(--space-comfortable)]">
      <div className="grid gap-[var(--space-comfortable)] sm:grid-cols-2">
        <SurfaceCard variant="low" radius="platter" padding="comfortable" className="flex items-center justify-between gap-4">
          <div className="flex items-center gap-3.5">
            <CategoryBadge icon={Landmark} tone="cyan" />
            <div>
              <h1 className="v-type-h2 m-0 text-[var(--text-primary)]">Bank Accounts &amp; Wallets</h1>
              <p className="v-type-compact m-0 text-[var(--text-secondary)]">
                {overview?.accountCount ?? 0} accounts on device
              </p>
            </div>
          </div>
          <StatusPill label="/api/v1/accounts" tone="teal" />
        </SurfaceCard>

        <SurfaceCard variant="low" radius="platter" padding="comfortable" className="flex items-center justify-between gap-4">
          <div className="flex items-center gap-3.5">
            <CategoryBadge icon={CreditCard} tone="purple" />
            <div>
              <h2 className="v-type-h2 m-0 text-[var(--text-primary)]">Debit &amp; Credit Cards</h2>
              <p className="v-type-compact m-0 text-[var(--text-secondary)]">
                {overview?.cardCount ?? 0} cards linked on device
              </p>
            </div>
          </div>
          <StatusPill label="/api/v1/cards" tone="lavender" />
        </SurfaceCard>
      </div>

      <EmptyState
        icon={Landmark}
        title="Accounts & Cards CRUD Foundation Ready"
        description="Account balance cards, credit card cycle badges, SegmentedList groups, and native edit dialogs are ready to wire to AccountBalanceRepository and CardRepository."
        badge={<KeycapHint keys="G A" />}
        action={
          <VittifyButton variant="primary" icon={ArrowRight} onClick={() => onNavigate('home')}>
            Back to Overview
          </VittifyButton>
        }
      />
    </div>
  )
}
