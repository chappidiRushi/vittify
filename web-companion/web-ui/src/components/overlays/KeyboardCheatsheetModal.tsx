import { KeycapHint } from '../ui/KeycapHint'
import { SegmentedList, SegmentedListItem, resolveListPosition } from '../ui/SegmentedList'
import { VittifyDialog } from './VittifyDialog'

interface ShortcutEntry {
  label: string
  keys: string
}

const GLOBAL_ACTIONS: ShortcutEntry[] = [
  { label: 'Global Add Transaction (Anywhere)', keys: 'Alt+N / N' },
  { label: 'Global Search Palette', keys: 'Ctrl+K' },
  { label: 'Toggle Privacy Mask', keys: 'M' },
  { label: 'Open Keyboard Cheatsheet', keys: 'Shift+?' },
  { label: 'Dismiss Modal / Selection', keys: 'Esc' },
]

const NAV_CHORDS: ShortcutEntry[] = [
  { label: 'Go to Home Dashboard', keys: 'G H' },
  { label: 'Go to Financial Insights', keys: 'G I' },
  { label: 'Go to Transactions', keys: 'G T' },
  { label: 'Go to Accounts & Cards', keys: 'G A' },
  { label: 'Go to Budgets & Plans', keys: 'G B' },
  { label: 'Go to Shortcuts', keys: 'G S' },
  { label: 'Go to Settings', keys: 'G ,' },
]

export function KeyboardCheatsheetSection() {
  return (
    <div className="grid gap-5 sm:grid-cols-2">
      <div className="space-y-2.5">
        <p className="v-type-keycap m-0 uppercase tracking-wider text-[var(--text-muted)]">
          Global Actions
        </p>
        <SegmentedList>
          {GLOBAL_ACTIONS.map((item, idx) => (
            <SegmentedListItem
              key={item.label}
              position={resolveListPosition(idx, GLOBAL_ACTIONS.length)}
              className="flex items-center justify-between gap-3 px-4 py-3"
            >
              <span className="v-type-title-row text-[var(--text-primary)]">{item.label}</span>
              <KeycapHint keys={item.keys} />
            </SegmentedListItem>
          ))}
        </SegmentedList>
      </div>

      <div className="space-y-2.5">
        <p className="v-type-keycap m-0 uppercase tracking-wider text-[var(--text-muted)]">
          Navigation Chords
        </p>
        <SegmentedList>
          {NAV_CHORDS.map((item, idx) => (
            <SegmentedListItem
              key={item.label}
              position={resolveListPosition(idx, NAV_CHORDS.length)}
              className="flex items-center justify-between gap-3 px-4 py-3"
            >
              <span className="v-type-title-row text-[var(--text-primary)]">{item.label}</span>
              <KeycapHint keys={item.keys} />
            </SegmentedListItem>
          ))}
        </SegmentedList>
      </div>
    </div>
  )
}

export function KeyboardCheatsheetModal({
  open,
  onClose,
}: {
  open: boolean
  onClose: () => void
}) {
  return (
    <VittifyDialog
      open={open}
      onClose={onClose}
      title="Keyboard Cheatsheet"
      description="Navigate across your encrypted local companion without leaving the keyboard."
      maxWidthPx={720}
    >
      <div className="overflow-y-auto p-6">
        <KeyboardCheatsheetSection />
      </div>
    </VittifyDialog>
  )
}
