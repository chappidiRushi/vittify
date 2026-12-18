import { CreditCard, Landmark, Wallet, type LucideIcon } from 'lucide-react'
import type { BadgeTone } from '../theme/tokens'
import { ANDROID_BRAND_ICON_MAP, AVAILABLE_ANDROID_ICONS } from './androidIconMap'

export interface BankVisual {
  icon: LucideIcon
  tone: BadgeTone
  iconSrc?: string | null
  brandColor?: string | null
  brandFill?: boolean
}

const BANK_ALIASES: Array<{ match: RegExp; iconName: string; color: string; tone: BadgeTone }> = [
  { match: /\bhdfc\b/i, iconName: 'ic_brand_hdfc_bank', color: '#004C8F', tone: 'blue' },
  { match: /\bicici\b/i, iconName: 'ic_brand_icici_bank', color: '#F37E20', tone: 'orange' },
  { match: /\baxis\b/i, iconName: 'ic_brand_axis_bank', color: '#97144D', tone: 'pink' },
  { match: /\bsbi\b|state bank/i, iconName: 'ic_brand_sbi', color: '#22409A', tone: 'blue' },
  { match: /\bkotak\b/i, iconName: 'ic_brand_kotak_mahindra_bank', color: '#ED1C24', tone: 'red' },
  { match: /\bidfc\b/i, iconName: 'ic_brand_idfc_first_bank', color: '#9D1D27', tone: 'red' },
  { match: /\bindusind\b/i, iconName: 'ic_brand_indusind_bank', color: '#8C2D2E', tone: 'red' },
  { match: /\byes bank\b/i, iconName: 'ic_brand_yes_bank', color: '#0050A0', tone: 'blue' },
  { match: /\bfederal\b/i, iconName: 'ic_brand_federal_bank', color: '#0057A6', tone: 'blue' },
  { match: /\bcanara\b/i, iconName: 'ic_brand_canara_bank', color: '#0093DD', tone: 'cyan' },
  { match: /\bbaroda\b|\bbob\b/i, iconName: 'ic_brand_bank_of_baroda', color: '#F26522', tone: 'orange' },
  { match: /\bau\b/i, iconName: 'ic_brand_au_bank', color: '#EC6423', tone: 'orange' },
  { match: /\bpaytm\b/i, iconName: 'ic_brand_paytm', color: '#00BAF2', tone: 'cyan' },
  { match: /\bamazon\b/i, iconName: 'ic_brand_amazon_pay', color: '#FF9900', tone: 'orange' },
  { match: /\bphonepe\b/i, iconName: 'ic_brand_phonepe', color: '#5F259F', tone: 'purple' },
  { match: /\bjupiter\b/i, iconName: 'ic_brand_jupiter_bank', color: '#F45D48', tone: 'orange' },
  { match: /\bhsbc\b/i, iconName: 'ic_brand_hsbc_bank', color: '#DB0011', tone: 'red' },
  { match: /\bciti\b/i, iconName: 'ic_brand_citi_bank', color: '#003B70', tone: 'blue' },
  { match: /\bchase\b/i, iconName: 'ic_brand_chase_bank', color: '#117ACA', tone: 'blue' },
  { match: /\bamex\b|american express/i, iconName: 'ic_brand_amex', color: '#2E77BC', tone: 'blue' },
  { match: /\bonecard\b/i, iconName: 'ic_brand_onecard', color: '#262626', tone: 'neutral' },
  { match: /\bslice\b/i, iconName: 'ic_brand_slice', color: '#7842F5', tone: 'purple' },
]

/**
 * Resolves bank/wallet/card logos matching Android's BrandIcons.getIconResource behavior.
 */
export function resolveBankVisual(
  bankName?: string | null,
  options?: {
    isCreditCard?: boolean
    isWallet?: boolean
    iconName?: string | null
    accountName?: string | null
  },
): BankVisual {
  const isWallet = Boolean(options?.isWallet) || /\bcash\b|\bwallet\b/i.test(bankName ?? '')
  const isCredit = Boolean(options?.isCreditCard)
  const fallbackIcon = isWallet ? Wallet : isCredit ? CreditCard : Landmark
  const fallbackTone: BadgeTone = isWallet ? 'purple' : isCredit ? 'orange' : 'cyan'

  const combined = `${bankName ?? ''} ${options?.accountName ?? ''}`.trim()
  for (const entry of BANK_ALIASES) {
    if (entry.match.test(combined) && AVAILABLE_ANDROID_ICONS.has(entry.iconName)) {
      return {
        icon: fallbackIcon,
        tone: entry.tone,
        iconSrc: `/icons/${entry.iconName}.webp`,
        brandColor: entry.color,
        brandFill: true,
      }
    }
  }

  const lowerBank = (bankName ?? '').trim().toLowerCase()
  const directBrand = ANDROID_BRAND_ICON_MAP[lowerBank]
  if (directBrand && AVAILABLE_ANDROID_ICONS.has(directBrand)) {
    return {
      icon: fallbackIcon,
      tone: fallbackTone,
      iconSrc: `/icons/${directBrand}.webp`,
      brandFill: true,
    }
  }

  if (isWallet && AVAILABLE_ANDROID_ICONS.has('type_finance_dollar_banknote')) {
    return {
      icon: Wallet,
      tone: 'green',
      iconSrc: '/icons/type_finance_dollar_banknote.webp',
      brandColor: '#15803D',
      brandFill: false,
    }
  }

  if (options?.iconName && AVAILABLE_ANDROID_ICONS.has(options.iconName)) {
    return {
      icon: fallbackIcon,
      tone: fallbackTone,
      iconSrc: `/icons/${options.iconName}.webp`,
      brandFill: options.iconName.startsWith('ic_brand_'),
    }
  }

  return { icon: fallbackIcon, tone: fallbackTone }
}
