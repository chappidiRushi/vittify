import { useState } from 'react'
import { Receipt, SlidersHorizontal, ArrowRight } from 'lucide-react'
import { useCompanion } from '../state/CompanionProvider'
import type { AppRouteId } from '../theme/settingsStore'
import { CategoryBadge } from '../components/financial/CategoryBadge'
import { EmptyState } from '../components/ui/EmptyState'
import { KeycapHint } from '../components/ui/KeycapHint'
import { SkeletonRowList } from '../components/ui/Skeleton'
import { StatusPill } from '../components/ui/StatusPill'
import { SurfaceCard } from '../components/ui/SurfaceCard'
import { VittifyButton } from '../components/ui/VittifyButton'

interface TransactionsPageProps {
  onNavigate: (route: AppRouteId) => void
}

/**
 * Figma Page / Transactions DataTable foundation view ready for /api/v1/transactions CRUD.
 */
export function TransactionsPage({ onNavigate }: TransactionsPageProps) {
  const { overview } = useCompanion()
  const [previewSkeleton, setPreviewSkeleton] = useState(false)

  return (
    <div className="space-y-[var(--space-comfortable)]">
      <SurfaceCard variant="low" radius="platter" padding="comfortable" className="flex flex-wrap items-center justify-between gap-4">
        <div className="flex items-center gap-3.5">
          <CategoryBadge icon={Receipt} tone="red" />
          <div>
            <h1 className="v-type-h1 m-0 text-[var(--text-primary)]">Transactions</h1>
            <p className="v-type-compact m-0 text-[var(--text-secondary)]">
              {overview?.transactionCount ?? 0} entries stored on {overview?.deviceName ?? 'your phone'}
            </p>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <StatusPill label="/api/v1/transactions · Next Step" tone="lavender" />
          <VittifyButton
            variant="tonal"
            size="compact"
            icon={SlidersHorizontal}
            onClick={() => setPreviewSkeleton((v) => !v)}
          >
            {previewSkeleton ? 'Hide Skeleton' : 'Preview Skeleton'}
          </VittifyButton>
        </div>
      </SurfaceCard>

      {previewSkeleton ? (
        <SkeletonRowList rows={5} />
      ) : (
        <EmptyState
          icon={Receipt}
          title="Transactions DataTable & Bulk Edit Ready"
          description="Selection checkboxes, DataTable/BulkActionBar, MoneyText directional figures, and native <dialog> CRUD forms are built and ready to bind to your phone's TransactionRepository endpoints."
          badge={<KeycapHint keys="G T" />}
          action={
            <VittifyButton variant="primary" icon={ArrowRight} onClick={() => onNavigate('home')}>
              Back to Overview
            </VittifyButton>
          }
        />
      )}
    </div>
  )
}
