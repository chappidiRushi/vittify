import type { DensityPresetId, FontPairingId, ThemeId } from './tokens'

export type AppRouteId =
  | 'home'
  | 'analytics'
  | 'transactions'
  | 'accounts'
  | 'budgets'
  | 'shortcuts'
  | 'settings'

/**
 * Splits settings into Phone-Inherited/Synced state vs Web-Only preferences,
 * matching Figma Section 4 & Settings Page (A vs B).
 */
export interface WebCompanionSettings {
  // A. Phone-Synced / Inherited preferences
  syncPhoneTheme: boolean
  privacyMask: boolean

  // B. Web-Only preferences (ready to sync to Android in future phase)
  themeId: ThemeId
  customAccentHex: string | null
  fontPairing: FontPairingId
  density: DensityPresetId
  railCollapsed: boolean
  defaultRoute: AppRouteId
  idleLockMinutes: number
  rememberHost: boolean
}

export const DEFAULT_WEB_SETTINGS: WebCompanionSettings = {
  syncPhoneTheme: true,
  privacyMask: false,
  themeId: 'catppuccin-macchiato',
  customAccentHex: null,
  fontPairing: 'theme-default',
  density: 'comfortable',
  railCollapsed: false,
  defaultRoute: 'home',
  idleLockMinutes: 15,
  rememberHost: true,
}

const STORAGE_KEY = 'vittify.web.settings.v1'

const VALID_THEMES = new Set<ThemeId>([
  'catppuccin-macchiato',
  'catppuccin-latte',
  'amoled-black',
  'rose-pine',
  'rose-pine-dawn',
  'nordic-slate',
  'forest-mint',
  'high-contrast',
])

const VALID_FONTS = new Set<FontPairingId>([
  'theme-default',
  'sn-pro',
  'plus-jakarta-sans',
  'inter',
  'atkinson-hyperlegible',
])

const VALID_DENSITIES = new Set<DensityPresetId>(['compact', 'comfortable', 'spacious'])
const VALID_ROUTES = new Set<AppRouteId>([
  'home',
  'analytics',
  'transactions',
  'accounts',
  'budgets',
  'shortcuts',
  'settings',
])

export function loadWebSettings(): WebCompanionSettings {
  if (typeof window === 'undefined') return DEFAULT_WEB_SETTINGS
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY)
    if (!raw) return DEFAULT_WEB_SETTINGS
    const parsed = JSON.parse(raw) as Partial<WebCompanionSettings>
    return {
      syncPhoneTheme:
        typeof parsed.syncPhoneTheme === 'boolean'
          ? parsed.syncPhoneTheme
          : DEFAULT_WEB_SETTINGS.syncPhoneTheme,
      privacyMask:
        typeof parsed.privacyMask === 'boolean'
          ? parsed.privacyMask
          : DEFAULT_WEB_SETTINGS.privacyMask,
      themeId:
        parsed.themeId && VALID_THEMES.has(parsed.themeId)
          ? parsed.themeId
          : DEFAULT_WEB_SETTINGS.themeId,
      customAccentHex:
        typeof parsed.customAccentHex === 'string' && /^#[0-9a-fA-F]{6}$/.test(parsed.customAccentHex)
          ? parsed.customAccentHex.toUpperCase()
          : null,
      fontPairing:
        parsed.fontPairing && VALID_FONTS.has(parsed.fontPairing)
          ? parsed.fontPairing
          : DEFAULT_WEB_SETTINGS.fontPairing,
      density:
        parsed.density && VALID_DENSITIES.has(parsed.density)
          ? parsed.density
          : DEFAULT_WEB_SETTINGS.density,
      railCollapsed:
        typeof parsed.railCollapsed === 'boolean'
          ? parsed.railCollapsed
          : DEFAULT_WEB_SETTINGS.railCollapsed,
      defaultRoute:
        parsed.defaultRoute && VALID_ROUTES.has(parsed.defaultRoute)
          ? parsed.defaultRoute
          : DEFAULT_WEB_SETTINGS.defaultRoute,
      idleLockMinutes:
        typeof parsed.idleLockMinutes === 'number' && parsed.idleLockMinutes >= 0
          ? parsed.idleLockMinutes
          : DEFAULT_WEB_SETTINGS.idleLockMinutes,
      rememberHost:
        typeof parsed.rememberHost === 'boolean'
          ? parsed.rememberHost
          : DEFAULT_WEB_SETTINGS.rememberHost,
    }
  } catch {
    return DEFAULT_WEB_SETTINGS
  }
}

export function saveWebSettings(settings: WebCompanionSettings): void {
  if (typeof window === 'undefined') return
  try {
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(settings))
  } catch {
    // Ignore storage quota or private-mode errors
  }
}
