import {
  createContext,
  useCallback,
  useContext,
  useLayoutEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from 'react'
import type {
  CompanionBootstrapSettingsDto,
  PhoneThemeStateDto,
  WebCompanionPreferencesDto,
} from '../types/companion'
import {
  DEFAULT_WEB_SETTINGS,
  loadWebSettings,
  saveWebSettings,
  type AppRouteId,
  type WebCompanionSettings,
} from './settingsStore'
import {
  buildCssVariablesForConfig,
  THEME_PRESETS,
  type DensityPresetId,
  type FontPairingId,
  type ThemeId,
  type ThemePresetDefinition,
} from './tokens'

interface ThemeContextValue {
  settings: WebCompanionSettings
  phoneTheme: PhoneThemeStateDto | null
  activePreset: ThemePresetDefinition
  effectiveCustomAccent: string | null
  setThemeId: (id: ThemeId) => void
  setCustomAccentHex: (hex: string | null) => void
  setFontPairing: (font: FontPairingId) => void
  setDensity: (density: DensityPresetId) => void
  setSyncPhoneTheme: (enabled: boolean) => void
  setPrivacyMask: (masked: boolean) => void
  togglePrivacyMask: () => void
  setRailCollapsed: (collapsed: boolean) => void
  toggleRailCollapsed: () => void
  setDefaultRoute: (route: AppRouteId) => void
  setIdleLockMinutes: (minutes: number) => void
  setRememberHost: (remember: boolean) => void
  resetSettings: () => void
  hydrateFromPhoneSettings: (bootstrap: CompanionBootstrapSettingsDto) => void
  applyLivePhoneTheme: (phoneTheme: PhoneThemeStateDto) => void
  registerRemoteSaver: (saver: ((prefs: WebCompanionPreferencesDto) => void) | null) => void
}

const ThemeContext = createContext<ThemeContextValue | null>(null)

function coerceThemeId(id: string): ThemeId {
  return id in THEME_PRESETS ? (id as ThemeId) : 'catppuccin-macchiato'
}

export function toWebPreferencesDto(s: WebCompanionSettings): WebCompanionPreferencesDto {
  return {
    syncPhoneTheme: s.syncPhoneTheme,
    themeId: s.themeId,
    customAccentHex: s.customAccentHex,
    fontPairing: s.fontPairing,
    density: s.density,
    railCollapsed: s.railCollapsed,
    privacyMask: s.privacyMask,
    defaultRoute: s.defaultRoute,
    idleLockMinutes: s.idleLockMinutes,
    rememberHost: s.rememberHost,
  }
}

export function ThemeProvider({ children }: { children: ReactNode }) {
  const [settings, setSettings] = useState<WebCompanionSettings>(loadWebSettings)
  const [phoneTheme, setPhoneTheme] = useState<PhoneThemeStateDto | null>(null)
  const remoteSaverRef = useRef<((prefs: WebCompanionPreferencesDto) => void) | null>(null)

  const registerRemoteSaver = useCallback(
    (saver: ((prefs: WebCompanionPreferencesDto) => void) | null) => {
      remoteSaverRef.current = saver
    },
    [],
  )

  const updateSettings = useCallback(
    (updater: (prev: WebCompanionSettings) => WebCompanionSettings, persistRemote = true) => {
      setSettings((prev) => {
        const next = updater(prev)
        saveWebSettings(next)
        if (persistRemote && remoteSaverRef.current) {
          remoteSaverRef.current(toWebPreferencesDto(next))
        }
        return next
      })
    },
    [],
  )

  const hydrateFromPhoneSettings = useCallback(
    (bootstrap: CompanionBootstrapSettingsDto) => {
      setPhoneTheme(bootstrap.phoneTheme)
      const wp = bootstrap.webPreferences
      const merged: WebCompanionSettings = {
        syncPhoneTheme: wp.syncPhoneTheme,
        themeId: coerceThemeId(wp.themeId),
        customAccentHex: wp.customAccentHex ?? null,
        fontPairing: (wp.fontPairing as FontPairingId) || 'theme-default',
        density: (wp.density as DensityPresetId) || 'comfortable',
        railCollapsed: wp.railCollapsed,
        privacyMask: wp.privacyMask,
        defaultRoute: (wp.defaultRoute as AppRouteId) || 'home',
        idleLockMinutes: wp.idleLockMinutes,
        rememberHost: wp.rememberHost,
      }
      saveWebSettings(merged)
      setSettings(merged)
    },
    [],
  )

  const applyLivePhoneTheme = useCallback((nextPhoneTheme: PhoneThemeStateDto) => {
    setPhoneTheme(nextPhoneTheme)
  }, [])

  const effectiveThemeId: ThemeId =
    settings.syncPhoneTheme && phoneTheme
      ? coerceThemeId(phoneTheme.suggestedWebThemeId)
      : settings.themeId

  const effectiveCustomAccent: string | null =
    settings.syncPhoneTheme && phoneTheme ? phoneTheme.accentHex : settings.customAccentHex

  const activePreset = THEME_PRESETS[effectiveThemeId] ?? THEME_PRESETS['catppuccin-macchiato']

  useLayoutEffect(() => {
    const root = document.documentElement
    const vars = buildCssVariablesForConfig({
      themeId: effectiveThemeId,
      fontPairing: settings.fontPairing,
      density: settings.density,
      customAccentHex: effectiveCustomAccent,
    })

    for (const [key, val] of Object.entries(vars)) {
      root.style.setProperty(key, val)
    }

    root.dataset.vittifyTheme = activePreset.id
    root.dataset.vittifyScheme = activePreset.scheme
    root.dataset.vittifyDensity = settings.density
    root.classList.toggle('dark', activePreset.scheme === 'dark')
    root.classList.toggle('light', activePreset.scheme === 'light')
    root.style.colorScheme = activePreset.scheme

    const themeColorMeta = document.querySelector('meta[name="theme-color"]')
    if (themeColorMeta) {
      themeColorMeta.setAttribute('content', activePreset.palette.surface.canvas)
    }
  }, [activePreset, effectiveCustomAccent, effectiveThemeId, settings.density, settings.fontPairing])

  const value = useMemo<ThemeContextValue>(
    () => ({
      settings,
      phoneTheme,
      activePreset,
      effectiveCustomAccent,
      setThemeId: (themeId) => updateSettings((s) => ({ ...s, themeId, syncPhoneTheme: false })),
      setCustomAccentHex: (customAccentHex) =>
        updateSettings((s) => ({
          ...s,
          customAccentHex: customAccentHex?.toUpperCase() ?? null,
          syncPhoneTheme: false,
        })),
      setFontPairing: (fontPairing) => updateSettings((s) => ({ ...s, fontPairing })),
      setDensity: (density) => updateSettings((s) => ({ ...s, density })),
      setSyncPhoneTheme: (syncPhoneTheme) => updateSettings((s) => ({ ...s, syncPhoneTheme })),
      setPrivacyMask: (privacyMask) => updateSettings((s) => ({ ...s, privacyMask })),
      togglePrivacyMask: () => updateSettings((s) => ({ ...s, privacyMask: !s.privacyMask })),
      setRailCollapsed: (railCollapsed) => updateSettings((s) => ({ ...s, railCollapsed })),
      toggleRailCollapsed: () => updateSettings((s) => ({ ...s, railCollapsed: !s.railCollapsed })),
      setDefaultRoute: (defaultRoute) => updateSettings((s) => ({ ...s, defaultRoute })),
      setIdleLockMinutes: (idleLockMinutes) => updateSettings((s) => ({ ...s, idleLockMinutes })),
      setRememberHost: (rememberHost) => updateSettings((s) => ({ ...s, rememberHost })),
      resetSettings: () => {
        saveWebSettings(DEFAULT_WEB_SETTINGS)
        setSettings(DEFAULT_WEB_SETTINGS)
        remoteSaverRef.current?.(toWebPreferencesDto(DEFAULT_WEB_SETTINGS))
      },
      hydrateFromPhoneSettings,
      applyLivePhoneTheme,
      registerRemoteSaver,
    }),
    [
      activePreset,
      applyLivePhoneTheme,
      effectiveCustomAccent,
      hydrateFromPhoneSettings,
      phoneTheme,
      registerRemoteSaver,
      settings,
      updateSettings,
    ],
  )

  return <ThemeContext.Provider value={value}>{children}</ThemeContext.Provider>
}

export function useVittifyTheme(): ThemeContextValue {
  const ctx = useContext(ThemeContext)
  if (!ctx) {
    throw new Error('useVittifyTheme must be used inside ThemeProvider')
  }
  return ctx
}
