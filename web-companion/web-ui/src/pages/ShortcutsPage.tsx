import { Zap } from 'lucide-react'
import { KeyboardCheatsheetSection } from '../components/overlays/KeyboardCheatsheetModal'
import { CategoryBadge } from '../components/financial/CategoryBadge'
import { StatusPill } from '../components/ui/StatusPill'
import { SurfaceCard } from '../components/ui/SurfaceCard'

/**
 * Figma Page / Shortcuts & Keyboard Cheatsheet (14:539).
 */
export function ShortcutsPage() {
  return (
    <div className="space-y-[var(--space-comfortable)]">
      <SurfaceCard variant="low" radius="platter" padding="comfortable" className="space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-3.5">
            <CategoryBadge icon={Zap} tone="yellow" />
            <div>
              <h1 className="v-type-h1 m-0 text-[var(--text-primary)]">
                Keyboard Shortcuts &amp; Templates
              </h1>
              <p className="v-type-compact m-0 text-[var(--text-secondary)]">
                Use global keys and G-chords anywhere inside Vittify Web.
              </p>
            </div>
          </div>
          <StatusPill label="Shift+? Anytime" tone="amber" />
        </div>

        <KeyboardCheatsheetSection />
      </SurfaceCard>
    </div>
  )
}
