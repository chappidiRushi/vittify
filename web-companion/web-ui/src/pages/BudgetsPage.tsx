import { ArrowRight, PieChart } from 'lucide-react'
import type { AppRouteId } from '../theme/settingsStore'
import { EmptyState } from '../components/ui/EmptyState'
import { KeycapHint } from '../components/ui/KeycapHint'
import { StatusPill } from '../components/ui/StatusPill'
import { VittifyButton } from '../components/ui/VittifyButton'

/**
 * Figma Page / Budgets & Plans ready placeholder (Phase 2 scope).
 */
export function BudgetsPage({ onNavigate }: { onNavigate: (route: AppRouteId) => void }) {
  return (
    <div className="space-y-[var(--space-comfortable)]">
      <EmptyState
        icon={PieChart}
        title="Budgets & Recurring Subscriptions"
        description="Monthly category caps, spending progress bars, and UPI/auto-pay subscription mandates will sync here after Phase 1 Bank Accounts, Cards, and Transactions CRUD."
        badge={
          <div className="flex items-center gap-2">
            <StatusPill label="Phase 2" tone="amber" />
            <KeycapHint keys="G B" />
          </div>
        }
        action={
          <VittifyButton variant="tonal" icon={ArrowRight} onClick={() => onNavigate('transactions')}>
            Go to Transactions
          </VittifyButton>
        }
      />
    </div>
  )
}
