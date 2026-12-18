import { useState } from 'react'
import { ArrowUpRight, RotateCcw, Zap } from 'lucide-react'
import type { AppDestination } from '../navigation/router'
import {
  DEFAULT_IN_APP_SHORTCUT_IDS,
  IN_APP_SHORTCUTS,
  loadActiveInAppShortcutIds,
  saveActiveInAppShortcutIds,
  type InAppShortcutDef,
  type InAppShortcutId,
} from '../utils/inAppShortcuts'
import { useVittifyTheme } from '../theme/ThemeProvider'
import { CategoryBadge } from '../components/financial/CategoryBadge'
import { TransactionEditorModal } from '../components/modals/TransactionEditorModal'
import { KeyboardCheatsheetModal, KeyboardCheatsheetSection } from '../components/overlays/KeyboardCheatsheetModal'
import { useToast } from '../components/overlays/ToastHost'
import { KeycapHint } from '../components/ui/KeycapHint'
import { SegmentedList, SegmentedListItem, resolveListPosition } from '../components/ui/SegmentedList'
import { StatusPill } from '../components/ui/StatusPill'
import { SurfaceCard } from '../components/ui/SurfaceCard'
import { Switch } from '../components/ui/Switch'
import { VittifyButton } from '../components/ui/VittifyButton'

interface ShortcutsPageProps {
  onNavigate: (dest: AppDestination) => void
}

/**
 * In-App Quick Shortcuts (mirroring Android's HomeShortcutsWidget) + Desktop Keyboard Cheatsheet.
 */
export function ShortcutsPage({ onNavigate }: ShortcutsPageProps) {
  const { togglePrivacyMask, settings } = useVittifyTheme()
  const { showToast } = useToast()

  const [activeIds, setActiveIds] = useState<InAppShortcutId[]>(loadActiveInAppShortcutIds)
  const [quickAddOpen, setQuickAddOpen] = useState(false)
  const [cheatsheetOpen, setCheatsheetOpen] = useState(false)

  const togglePinned = (id: InAppShortcutId, checked: boolean) => {
    const next = checked
      ? Array.from(new Set([...activeIds, id]))
      : activeIds.filter((item) => item !== id)
    setActiveIds(next)
    saveActiveInAppShortcutIds(next)
  }

  const handleLaunch = (sc: InAppShortcutDef) => {
    switch (sc.id) {
      case 'QUICK_ADD':
        setQuickAddOpen(true)
        break
      case 'ANALYTICS':
        onNavigate({ route: 'analytics' })
        break
      case 'TRANSACTIONS':
        onNavigate({ route: 'transactions' })
        break
      case 'ACCOUNTS':
        onNavigate({ route: 'accounts' })
        break
      case 'BUDGETS':
      case 'CATEGORIES':
        onNavigate({ route: 'budgets' })
        break
      case 'APPEARANCE':
      case 'SETTINGS':
        onNavigate({ route: 'settings' })
        break
      case 'PRIVACY_MASK':
        togglePrivacyMask()
        showToast({
          message: settings.privacyMask ? 'Amounts revealed' : 'Privacy mask enabled',
          tone: 'neutral',
          durationMs: 2200,
        })
        break
      case 'KEY_GUIDE':
        setCheatsheetOpen(true)
        break
    }
  }

  return (
    <div className="space-y-[var(--space-comfortable)]">
      <SurfaceCard variant="low" radius="platter" padding="comfortable" className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-3.5">
            <CategoryBadge icon={Zap} tone="yellow" />
            <div>
              <h1 className="v-type-h1 m-0 text-[var(--text-primary)]">Quick App Shortcuts</h1>
              <p className="v-type-compact m-0 text-[var(--text-secondary)]">
                Pin in-app destinations &amp; actions to your Home dashboard — just like Android
              </p>
            </div>
          </div>

          <VittifyButton
            variant="tonal"
            size="compact"
            icon={RotateCcw}
            onClick={() => {
              setActiveIds(DEFAULT_IN_APP_SHORTCUT_IDS)
              saveActiveInAppShortcutIds(DEFAULT_IN_APP_SHORTCUT_IDS)
              showToast({ message: 'Restored default Home shortcuts.', tone: 'mint' })
            }}
          >
            Reset Defaults
          </VittifyButton>
        </div>

        <SegmentedList>
          {IN_APP_SHORTCUTS.map((sc, idx) => {
            const pinned = activeIds.includes(sc.id)
            return (
              <SegmentedListItem
                key={sc.id}
                position={resolveListPosition(idx, IN_APP_SHORTCUTS.length)}
                className="flex flex-wrap items-center justify-between gap-3 px-4 py-3"
              >
                <button
                  type="button"
                  onClick={() => handleLaunch(sc)}
                  className="flex min-w-0 flex-1 cursor-pointer items-center gap-3 border-0 bg-transparent p-0 text-left"
                >
                  <CategoryBadge icon={sc.icon} tone={sc.tone} size="compact" />
                  <div className="min-w-0">
                    <div className="flex items-center gap-2">
                      <span className="v-type-title-row text-[var(--text-primary)]">{sc.title}</span>
                      {sc.chord && <KeycapHint keys={sc.chord} />}
                    </div>
                    <p className="v-type-caption m-0 truncate text-[var(--text-secondary)]">
                      {sc.description}
                    </p>
                  </div>
                </button>

                <div className="flex items-center gap-3">
                  <VittifyButton
                    variant="tonal"
                    size="compact"
                    icon={ArrowUpRight}
                    onClick={() => handleLaunch(sc)}
                  >
                    Open
                  </VittifyButton>
                  <div className="min-w-[110px]">
                    <Switch
                      id={`shortcut-pin-${sc.id}`}
                      label={pinned ? 'On Home' : 'Hidden'}
                      checked={pinned}
                      onChange={(checked) => togglePinned(sc.id, checked)}
                    />
                  </div>
                </div>
              </SegmentedListItem>
            )
          })}
        </SegmentedList>
      </SurfaceCard>

      <SurfaceCard variant="low" radius="platter" padding="comfortable" className="space-y-4">
        <div className="flex items-center justify-between gap-2">
          <h2 className="v-type-title-card m-0 text-[var(--text-primary)]">
            Keyboard Cheatsheet (Shift+?)
          </h2>
          <StatusPill label="Desktop Chords" tone="lavender" />
        </div>
        <KeyboardCheatsheetSection />
      </SurfaceCard>

      <TransactionEditorModal open={quickAddOpen} onClose={() => setQuickAddOpen(false)} />
      <KeyboardCheatsheetModal open={cheatsheetOpen} onClose={() => setCheatsheetOpen(false)} />
    </div>
  )
}
