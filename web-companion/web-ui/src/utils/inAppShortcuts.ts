import {
  BarChart3,
  Eye,
  FolderOpen,
  Keyboard,
  Landmark,
  Palette,
  PieChart,
  Plus,
  Receipt,
  Settings,
  WalletCards,
  type LucideIcon,
} from 'lucide-react'
import type { BadgeTone } from '../theme/tokens'

export type InAppShortcutId =
  | 'ANALYTICS'
  | 'TRANSACTIONS'
  | 'ACCOUNTS'
  | 'BUDGETS'
  | 'CATEGORIES'
  | 'QUICK_ADD'
  | 'PRIVACY_MASK'
  | 'APPEARANCE'
  | 'SETTINGS'
  | 'KEY_GUIDE'

export interface InAppShortcutDef {
  id: InAppShortcutId
  title: string
  description: string
  icon: LucideIcon
  tone: BadgeTone
  chord?: string
}

export const IN_APP_SHORTCUTS: InAppShortcutDef[] = [
  {
    id: 'QUICK_ADD',
    title: 'Add Transaction',
    description: 'Log an expense, income, or transfer via NLP',
    icon: Plus,
    tone: 'green',
    chord: 'Alt+N',
  },
  {
    id: 'ANALYTICS',
    title: 'Insights',
    description: 'Detailed spending, income & category charts',
    icon: BarChart3,
    tone: 'blue',
    chord: 'G I',
  },
  {
    id: 'TRANSACTIONS',
    title: 'Transactions',
    description: 'Open full card-list ledger & bulk tools',
    icon: Receipt,
    tone: 'red',
    chord: 'G T',
  },
  {
    id: 'ACCOUNTS',
    title: 'Accounts',
    description: 'Manage bank accounts, wallets & cards',
    icon: Landmark,
    tone: 'cyan',
    chord: 'G A',
  },
  {
    id: 'BUDGETS',
    title: 'Budgets',
    description: 'Monthly caps & recurring subscriptions',
    icon: PieChart,
    tone: 'purple',
    chord: 'G B',
  },
  {
    id: 'CATEGORIES',
    title: 'Categories',
    description: 'Browse 33 categories & 200+ subcategories',
    icon: FolderOpen,
    tone: 'orange',
  },
  {
    id: 'PRIVACY_MASK',
    title: 'Privacy Mask',
    description: 'Hide or reveal sensitive monetary figures',
    icon: Eye,
    tone: 'blue',
    chord: 'M',
  },
  {
    id: 'APPEARANCE',
    title: 'Themes',
    description: 'Switch presets, typography & phone theme sync',
    icon: Palette,
    tone: 'pink',
    chord: 'G ,',
  },
  {
    id: 'SETTINGS',
    title: 'Settings',
    description: 'Auto-lock, phone sync & browser prefs',
    icon: Settings,
    tone: 'neutral',
  },
  {
    id: 'KEY_GUIDE',
    title: 'Key Chords',
    description: 'Open desktop keyboard shortcuts guide',
    icon: Keyboard,
    tone: 'yellow',
    chord: 'Shift+?',
  },
]

const STORAGE_KEY = 'vittify.web.inAppShortcuts.v1'

export const DEFAULT_IN_APP_SHORTCUT_IDS: InAppShortcutId[] = [
  'QUICK_ADD',
  'ANALYTICS',
  'TRANSACTIONS',
  'ACCOUNTS',
  'BUDGETS',
  'CATEGORIES',
  'PRIVACY_MASK',
  'KEY_GUIDE',
]

const VALID_IDS = new Set<string>(IN_APP_SHORTCUTS.map((s) => s.id))

export function loadActiveInAppShortcutIds(): InAppShortcutId[] {
  if (typeof window === 'undefined') return DEFAULT_IN_APP_SHORTCUT_IDS
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY)
    if (!raw) return DEFAULT_IN_APP_SHORTCUT_IDS
    const parsed = JSON.parse(raw) as unknown
    if (!Array.isArray(parsed)) return DEFAULT_IN_APP_SHORTCUT_IDS
    const filtered = parsed.filter(
      (id): id is InAppShortcutId => typeof id === 'string' && VALID_IDS.has(id),
    )
    return filtered.length > 0 ? filtered : []
  } catch {
    return DEFAULT_IN_APP_SHORTCUT_IDS
  }
}

export function saveActiveInAppShortcutIds(ids: InAppShortcutId[]): void {
  if (typeof window === 'undefined') return
  try {
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(ids))
  } catch {
    // Ignore storage quota errors
  }
}

export { WalletCards }
