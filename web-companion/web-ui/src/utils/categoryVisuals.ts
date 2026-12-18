import {
  Activity,
  Award,
  Baby,
  Banknote,
  Briefcase,
  Building2,
  Car,
  CreditCard,
  Dog,
  Droplets,
  Film,
  Gift,
  HandCoins,
  HeartHandshake,
  HeartPulse,
  Home,
  Landmark,
  Layers,
  PartyPopper,
  Percent,
  Plane,
  Receipt,
  Repeat,
  Scissors,
  ShieldCheck,
  ShoppingBag,
  ShoppingBasket,
  Sparkles,
  TrendingUp,
  Tv,
  Utensils,
  Wallet,
  Wrench,
  Zap,
  type LucideIcon,
} from 'lucide-react'
import type { BadgeTone, FinancialTone } from '../theme/tokens'
import type { TransactionTypeDto } from '../types/companion'
import {
  ANDROID_BRAND_ICON_MAP,
  ANDROID_CATEGORY_ICON_MAP,
  ANDROID_SUBCATEGORY_ICON_MAP,
  AVAILABLE_ANDROID_ICONS,
} from './androidIconMap'

export interface ResolvedVisual {
  icon: LucideIcon
  tone: BadgeTone
  iconSrc?: string | null
  hexColor?: string | null
  brandFill?: boolean
}

export function mapTransactionTypeToTone(type: TransactionTypeDto): FinancialTone {
  switch (type?.toUpperCase()) {
    case 'INCOME':
      return 'income'
    case 'EXPENSE':
      return 'expense'
    case 'TRANSFER':
      return 'transfer'
    case 'INVESTMENT':
      return 'investment'
    case 'CREDIT':
      return 'credit'
    default:
      return 'neutral'
  }
}

const SUBCAT_BY_LOWER = new Map<string, { iconName: string; color: string }>()
for (const [name, entry] of Object.entries(ANDROID_SUBCATEGORY_ICON_MAP)) {
  SUBCAT_BY_LOWER.set(name.trim().toLowerCase(), entry)
}

const CAT_BY_LOWER = new Map<string, { iconName: string; color: string }>()
for (const [name, entry] of Object.entries(ANDROID_CATEGORY_ICON_MAP)) {
  CAT_BY_LOWER.set(name.trim().toLowerCase(), entry)
}

function toIconUrl(iconName?: string | null): string | null {
  if (!iconName) return null
  const clean = iconName.trim()
  if (!clean || !AVAILABLE_ANDROID_ICONS.has(clean)) return null
  return `/icons/${clean}.webp`
}

function matchBrandIcon(text?: string | null): string | null {
  if (!text) return null
  const lower = text.trim().toLowerCase()
  if (!lower) return null
  if (ANDROID_BRAND_ICON_MAP[lower]) {
    return ANDROID_BRAND_ICON_MAP[lower]
  }
  // Check longest brand keys first so "amazon pay" beats "amazon"
  const keys = Object.keys(ANDROID_BRAND_ICON_MAP).sort((a, b) => b.length - a.length)
  for (const key of keys) {
    if (key.length >= 3 && lower.includes(key)) {
      return ANDROID_BRAND_ICON_MAP[key]
    }
  }
  return null
}

function resolveLucideFallback(category: string, txType?: TransactionTypeDto): {
  icon: LucideIcon
  tone: BadgeTone
} {
  const c = category.trim().toLowerCase()
  const upperType = txType?.toUpperCase()

  if (c.includes('food') || c.includes('dining') || c.includes('coffee') || c.includes('drink') || c.includes('restaurant')) {
    return { icon: Utensils, tone: 'orange' }
  }
  if (c.includes('grocer') || c.includes('mart') || c.includes('vegetable') || c.includes('fruit')) {
    return { icon: ShoppingBasket, tone: 'green' }
  }
  if (c.includes('transport') || c.includes('transit') || c.includes('fuel') || c.includes('uber') || c.includes('auto') || c.includes('cab')) {
    return { icon: Car, tone: 'blue' }
  }
  if (c.includes('travel') || c.includes('flight') || c.includes('hotel') || c.includes('trip')) {
    return { icon: Plane, tone: 'cyan' }
  }
  if (c.includes('shop') || c.includes('cloth') || c.includes('apparel')) {
    return { icon: ShoppingBag, tone: 'pink' }
  }
  if (c.includes('home') || c.includes('rent') || c.includes('housing')) {
    return { icon: Home, tone: 'yellow' }
  }
  if (c.includes('entertain') || c.includes('movie') || c.includes('music')) {
    return { icon: Film, tone: 'pink' }
  }
  if (c.includes('event') || c.includes('party') || c.includes('birthday')) {
    return { icon: PartyPopper, tone: 'purple' }
  }
  if (c.includes('med') || c.includes('health') || c.includes('pharmacy')) {
    return { icon: HeartPulse, tone: 'red' }
  }
  if (c.includes('personal') || c.includes('salon') || c.includes('groom')) {
    return { icon: Scissors, tone: 'purple' }
  }
  if (c.includes('fit') || c.includes('gym') || c.includes('sport')) {
    return { icon: Activity, tone: 'green' }
  }
  if (c.includes('service') || c.includes('laundry') || c.includes('repair')) {
    return { icon: Wrench, tone: 'orange' }
  }
  if (c.includes('sub') || c.includes('stream')) {
    return { icon: Tv, tone: 'cyan' }
  }
  if (c.includes('credit bill') || c.includes('credit') || upperType === 'CREDIT') {
    return { icon: CreditCard, tone: 'orange' }
  }
  if (c.includes('emi') || c.includes('loan')) {
    return { icon: CalendarOrPercentFallback(), tone: 'red' }
  }
  if (c.includes('bill') || c.includes('util') || c.includes('electric') || c.includes('internet')) {
    return { icon: Zap, tone: 'yellow' }
  }
  if (c.includes('invest') || c.includes('mutual') || c.includes('sip') || upperType === 'INVESTMENT') {
    return { icon: TrendingUp, tone: 'cyan' }
  }
  if (c.includes('support') || c.includes('help') || c.includes('family')) {
    return { icon: HeartHandshake, tone: 'purple' }
  }
  if (c.includes('insur')) {
    return { icon: ShieldCheck, tone: 'red' }
  }
  if (c.includes('tax')) {
    return { icon: Landmark, tone: 'orange' }
  }
  if (c.includes('top-up') || c.includes('topup') || c.includes('recharge')) {
    return { icon: Wallet, tone: 'yellow' }
  }
  if (c.includes('child') || c.includes('kid') || c.includes('school')) {
    return { icon: Baby, tone: 'green' }
  }
  if (c.includes('pet')) {
    return { icon: Dog, tone: 'red' }
  }
  if (c.includes('business')) {
    return { icon: Building2, tone: 'blue' }
  }
  if (c.includes('self transfer') || c.includes('transfer') || upperType === 'TRANSFER') {
    return { icon: Repeat, tone: 'purple' }
  }
  if (c.includes('saving')) {
    return { icon: Award, tone: 'green' }
  }
  if (c.includes('gift')) {
    return { icon: Gift, tone: 'orange' }
  }
  if (c.includes('lent') || c.includes('lend')) {
    return { icon: HandCoins, tone: 'green' }
  }
  if (c.includes('donat') || c.includes('charity')) {
    return { icon: Droplets, tone: 'pink' }
  }
  if (c.includes('hidden') || c.includes('fee') || c.includes('charge')) {
    return { icon: Layers, tone: 'red' }
  }
  if (c.includes('cash') || c.includes('atm') || c.includes('withdraw')) {
    return { icon: Banknote, tone: 'green' }
  }
  if (c.includes('income') || c.includes('salary') || c.includes('refund') || upperType === 'INCOME') {
    return { icon: Briefcase, tone: 'green' }
  }
  if (c.includes('misc') || c.includes('other')) {
    return { icon: Sparkles, tone: 'neutral' }
  }
  return { icon: Receipt, tone: 'neutral' }
}

function CalendarOrPercentFallback(): LucideIcon {
  return Percent
}

/**
 * Resolves the icon badge for a transaction, category, or subcategory using Android's
 * bundled icon assets (/icons/<iconName>.webp) with color-matched Lucide fallback.
 */
export function resolveCategoryVisual(
  category: string,
  txType?: TransactionTypeDto,
  options?: {
    subcategory?: string | null
    iconName?: string | null
    merchantName?: string | null
    hexColor?: string | null
  },
): ResolvedVisual {
  const fallback = resolveLucideFallback(category, txType)
  const subKey = options?.subcategory?.trim().toLowerCase() ?? ''
  const catKey = category.trim().toLowerCase()

  const explicitUrl = toIconUrl(options?.iconName)
  if (explicitUrl) {
    return {
      icon: fallback.icon,
      tone: fallback.tone,
      iconSrc: explicitUrl,
      hexColor: options?.hexColor ?? CAT_BY_LOWER.get(catKey)?.color ?? null,
      brandFill: options?.iconName?.startsWith('ic_brand_'),
    }
  }

  // Prefer subcategory's Android icon when present (e.g. Tea & Coffee, Swiggy, Books, Cab)
  if (subKey) {
    const subEntry = SUBCAT_BY_LOWER.get(subKey)
    const subUrl = toIconUrl(subEntry?.iconName)
    if (subUrl) {
      return {
        icon: fallback.icon,
        tone: fallback.tone,
        iconSrc: subUrl,
        hexColor: subEntry?.color ?? CAT_BY_LOWER.get(catKey)?.color ?? null,
        brandFill: subEntry?.iconName?.startsWith('ic_brand_'),
      }
    }
  }

  // Check brand icon match on merchant (e.g. Starbucks, KFC, McDonald's, Netflix, Pharmeasy)
  const merchantBrand = matchBrandIcon(options?.merchantName)
  const merchantUrl = toIconUrl(merchantBrand)
  if (merchantUrl) {
    return {
      icon: fallback.icon,
      tone: fallback.tone,
      iconSrc: merchantUrl,
      hexColor: CAT_BY_LOWER.get(catKey)?.color ?? null,
      brandFill: true,
    }
  }

  const catEntry = CAT_BY_LOWER.get(catKey)
  const catUrl = toIconUrl(catEntry?.iconName)
  if (catUrl) {
    return {
      icon: fallback.icon,
      tone: fallback.tone,
      iconSrc: catUrl,
      hexColor: options?.hexColor ?? catEntry?.color ?? null,
      brandFill: catEntry?.iconName?.startsWith('ic_brand_'),
    }
  }

  return {
    icon: fallback.icon,
    tone: fallback.tone,
    hexColor: options?.hexColor ?? catEntry?.color ?? null,
  }
}

export function resolveSubcategoryChipVisual(
  subcategoryName: string,
  categoryName: string,
  explicitIconName?: string | null,
  explicitColor?: string | null,
): ResolvedVisual {
  return resolveCategoryVisual(categoryName, undefined, {
    subcategory: subcategoryName,
    iconName: explicitIconName,
    hexColor: explicitColor,
  })
}

export const BADGE_TONE_CYCLE: BadgeTone[] = [
  'green',
  'orange',
  'blue',
  'purple',
  'cyan',
  'red',
  'pink',
  'yellow',
  'neutral',
]
