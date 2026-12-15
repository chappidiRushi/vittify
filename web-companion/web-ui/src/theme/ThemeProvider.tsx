import {
  createContext,
  useCallback,
  useContext,
  useLayoutEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react'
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
  activePreset: ThemePresetDefinition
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
}

const ThemeContext = createContext<ThemeContextValue | null>(null)

export function ThemeProvider({ children }: { children: ReactNode }) {
  const [settings, setSettings] = useState<WebCompanionSettings>(loadWebSettings)

  const updateSettings = useCallback(
    (updater: (prev: WebCompanionSettings) => WebCompanionSettings) => {
      setSettings((prev) => {
        const next = updater(prev)
        saveWebSettings(next)
        return next
      })
    },
    [],
  )

  const activePreset = THEME_PRESETS[settings.themeId] ?? THEME_PRESETS['catppuccin-macchiato']

  useLayoutEffect(() => {
    const root = document.documentElement
    const vars = buildCssVariablesForConfig({
      themeId: settings.themeId,
      fontPairing: settings.fontPairing,
      density: settings.density,
      customAccentHex: settings.customAccentHex,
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
  }, [activePreset, settings.customAccentHex, settings.density, settings.fontPairing, settings.themeId])

  const value = useMemo<ThemeContextValue>(
    () => ({
      settings,
      activePreset,
      setThemeId: (themeId) => updateSettings((s) => ({ ...s, themeId })),
      setCustomAccentHex: (customAccentHex) =>
        updateSettings((s) => ({ ...s, customAccentHex: customAccentHex?.toUpperCase() ?? null })),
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
      },
    }),
    [activePreset, settings, updateSettings],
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
