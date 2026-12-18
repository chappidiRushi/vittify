import { Dropdown } from 'primereact/dropdown'
import { Check, Palette, RotateCcw, Smartphone, Sparkles } from 'lucide-react'
import { useCompanion } from '../state/CompanionProvider'
import type { AppRouteId } from '../theme/settingsStore'
import { useVittifyTheme } from '../theme/ThemeProvider'
import {
  DENSITY_PRESETS,
  FONT_PAIRINGS,
  isValidHexColor,
  THEME_PRESET_LIST,
  type DensityPresetId,
  type FontPairingId,
} from '../theme/tokens'
import { useToast } from '../components/overlays/ToastHost'
import { StatusPill } from '../components/ui/StatusPill'
import { SurfaceCard } from '../components/ui/SurfaceCard'
import { Switch } from '../components/ui/Switch'
import { VittifyButton } from '../components/ui/VittifyButton'

const FONT_OPTIONS: Array<{ label: string; value: FontPairingId }> = [
  { label: 'Theme Default (Auto)', value: 'theme-default' },
  { label: FONT_PAIRINGS['sn-pro'].label, value: 'sn-pro' },
  { label: FONT_PAIRINGS['plus-jakarta-sans'].label, value: 'plus-jakarta-sans' },
  { label: FONT_PAIRINGS.inter.label, value: 'inter' },
  { label: FONT_PAIRINGS['atkinson-hyperlegible'].label, value: 'atkinson-hyperlegible' },
]

const ROUTE_OPTIONS: Array<{ label: string; value: AppRouteId }> = [
  { label: 'Home Dashboard', value: 'home' },
  { label: 'Financial Insights', value: 'analytics' },
  { label: 'Transactions Ledger', value: 'transactions' },
  { label: 'Accounts & Cards', value: 'accounts' },
  { label: 'Budgets & Plans', value: 'budgets' },
  { label: 'Shortcuts', value: 'shortcuts' },
]

const LOCK_OPTIONS = [
  { label: '5 minutes on inactivity', value: 5 },
  { label: '15 minutes on inactivity', value: 15 },
  { label: '30 minutes on inactivity', value: 30 },
  { label: 'Never auto-lock while open', value: 0 },
]

/**
 * Figma Page / Settings (15:878) — Section A (Phone-Inherited & Sync) vs Section B (Web Preferences).
 */
export function SettingsPage() {
  const { overview, baseUrl } = useCompanion()
  const {
    settings,
    phoneTheme,
    activePreset,
    effectiveCustomAccent,
    setThemeId,
    setCustomAccentHex,
    setFontPairing,
    setDensity,
    setSyncPhoneTheme,
    setPrivacyMask,
    setRememberHost,
    setDefaultRoute,
    setIdleLockMinutes,
    resetSettings,
  } = useVittifyTheme()
  const { showToast } = useToast()

  return (
    <div className="grid gap-[var(--space-comfortable)] lg:grid-cols-12">
      {/* Column A: App-Inherited & Live Phone Sync */}
      <div className="space-y-[var(--space-comfortable)] lg:col-span-5">
        <SurfaceCard variant="low" radius="platter" padding="comfortable" className="space-y-4">
          <div className="flex items-center justify-between gap-2">
            <h1 className="v-type-title-card m-0 font-extrabold text-[var(--financial-income)]">
              A. App-Inherited &amp; Phone Sync
            </h1>
            <StatusPill icon={Smartphone} label="Local Session" tone="mint" />
          </div>

          <div className="v-squircle rounded-[var(--radius-input)] bg-[var(--surface-container)] px-4 py-1.5">
            <Switch
              id="settings-phone-theme-sync"
              label="Sync mode & accent with phone"
              description="Inherits dark/light/AMOLED mode and accent hue live from Android."
              checked={settings.syncPhoneTheme}
              onChange={(checked) => {
                setSyncPhoneTheme(checked)
                showToast({
                  message: checked
                    ? 'Synced Mode & Accent live with your phone.'
                    : 'Switched to Web Companion theme override.',
                  tone: 'mint',
                })
              }}
            />
          </div>

          {phoneTheme && (
            <div className="v-squircle flex items-center justify-between gap-3 rounded-[var(--radius-badge)] bg-[var(--surface-container)] px-4 py-2.5">
              <span className="v-type-compact text-[var(--text-secondary)]">Phone Theme Signal</span>
              <span className="flex items-center gap-2 font-mono text-xs text-[var(--text-primary)]">
                <span
                  aria-hidden="true"
                  className="h-3 w-3 rounded-full border border-[var(--border-hairline)]"
                  style={{ backgroundColor: phoneTheme.accentHex }}
                />
                <span>
                  {phoneTheme.isAmoled ? 'AMOLED' : phoneTheme.isDark ? 'Dark' : 'Light'} ·{' '}
                  {phoneTheme.accentName}
                </span>
              </span>
            </div>
          )}

          <div className="v-squircle rounded-[var(--radius-input)] bg-[var(--surface-container)] px-4 py-1.5">
            <Switch
              id="settings-privacy-mask"
              label="Mask monetary amounts (M)"
              description="Replaces rupee digits with •••••• across cards, tables, and summaries."
              checked={settings.privacyMask}
              onChange={setPrivacyMask}
            />
          </div>

          <div className="space-y-2">
            <div className="v-squircle flex items-center justify-between rounded-[var(--radius-badge)] bg-[var(--surface-container)] px-4 py-2.5">
              <span className="v-type-compact text-[var(--text-secondary)]">Connected Phone</span>
              <span className="v-type-title-row text-[var(--text-primary)]">
                {overview?.deviceName ?? 'Android Device'}
              </span>
            </div>
            <div className="v-squircle flex items-center justify-between rounded-[var(--radius-badge)] bg-[var(--surface-container)] px-4 py-2.5">
              <span className="v-type-compact text-[var(--text-secondary)]">Synced Currency</span>
              <span className="v-type-title-row font-mono text-[var(--text-primary)]">
                {overview?.primaryCurrency ?? 'INR'} (from Phone)
              </span>
            </div>
            <div className="v-squircle flex items-center justify-between rounded-[var(--radius-badge)] bg-[var(--surface-container)] px-4 py-2.5">
              <span className="v-type-compact text-[var(--text-secondary)]">LAN Origin</span>
              <span className="v-type-caption font-mono text-[var(--text-primary)]">{baseUrl}</span>
            </div>
          </div>
        </SurfaceCard>

        <SurfaceCard variant="low" radius="platter" padding="comfortable" className="flex items-center justify-between gap-3">
          <div>
            <h2 className="v-type-title-row m-0 text-[var(--text-primary)]">Reset Web Preferences</h2>
            <p className="v-type-caption m-0 text-[var(--text-muted)]">
              Restore Catppuccin Macchiato &amp; Comfortable Figma defaults.
            </p>
          </div>
          <VittifyButton
            variant="tonal"
            size="compact"
            icon={RotateCcw}
            onClick={() => {
              resetSettings()
              showToast({ message: 'Web Companion theme & layout reset to defaults.', tone: 'lavender' })
            }}
          >
            Reset
          </VittifyButton>
        </SurfaceCard>
      </div>

      {/* Column B: Web Companion Theme, Typography & Layout Foundation */}
      <SurfaceCard
        variant="low"
        radius="platter"
        padding="comfortable"
        className="space-y-5 lg:col-span-7"
      >
        <div className="space-y-1">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="v-type-title-card m-0 font-extrabold text-[var(--accent-primary)]">
              B. Web Companion Preferences
            </h2>
            <StatusPill
              icon={Palette}
              label={`${activePreset.name} · ${activePreset.contrastBadge}`}
              tone="lavender"
            />
          </div>
          <p className="v-type-compact m-0 text-[var(--text-secondary)]">
            Stored on this browser today and structured to sync seamlessly with your phone profile.
          </p>
        </div>

        {/* 8 Figma Theme Presets Grid */}
        <div className="space-y-2.5">
          <span className="v-type-keycap block uppercase tracking-wider text-[var(--text-muted)]">
            THEME PRESETS (8 FIGMA VERIFIED · AA/AAA)
          </span>
          <div className="grid gap-2.5 sm:grid-cols-2 xl:grid-cols-4">
            {THEME_PRESET_LIST.map((preset) => {
              const selected = preset.id === activePreset.id
              return (
                <button
                  key={preset.id}
                  type="button"
                  aria-pressed={selected}
                  onClick={() => {
                    if (settings.syncPhoneTheme) {
                      showToast({
                        message: `Switched to ${preset.name} (Phone theme sync paused).`,
                        tone: 'lavender',
                      })
                    }
                    setThemeId(preset.id)
                  }}
                  style={{
                    backgroundColor: preset.palette.surface.low,
                    color: preset.palette.text.primary,
                    borderColor: selected ? preset.palette.accent.primary : preset.palette.border.hairline,
                  }}
                  className="v-tactile v-squircle flex min-h-20 cursor-pointer flex-col justify-between rounded-[var(--radius-badge)] border-2 p-3 text-left"
                >
                  <div className="flex w-full items-center justify-between gap-1">
                    <span className="truncate text-xs font-bold">{preset.shortName}</span>
                    {selected ? (
                      <Check
                        className="h-3.5 w-3.5 shrink-0"
                        style={{ color: preset.palette.accent.primary }}
                        aria-hidden="true"
                      />
                    ) : (
                      <span
                        aria-hidden="true"
                        className="h-2.5 w-2.5 shrink-0 rounded-full"
                        style={{ backgroundColor: preset.palette.accent.primary }}
                      />
                    )}
                  </div>
                  <div className="flex items-center justify-between gap-1">
                    <span
                      className="text-[10px] font-medium"
                      style={{ color: preset.palette.text.secondary }}
                    >
                      {preset.subtitle}
                    </span>
                    <span className="flex gap-1" aria-hidden="true">
                      <span
                        className="h-2 w-2 rounded-full"
                        style={{ backgroundColor: preset.palette.financial.income }}
                      />
                      <span
                        className="h-2 w-2 rounded-full"
                        style={{ backgroundColor: preset.palette.financial.expense }}
                      />
                    </span>
                  </div>
                </button>
              )
            })}
          </div>
        </div>

        {/* Custom Dynamic Accent Hue + Font Pairing + Density */}
        <div className="grid gap-3.5 sm:grid-cols-2">
          <div className="space-y-1.5">
            <label htmlFor="pref-font-pairing" className="v-type-pill block text-[var(--text-secondary)]">
              Typography Pairing
            </label>
            <Dropdown
              inputId="pref-font-pairing"
              value={settings.fontPairing}
              options={FONT_OPTIONS}
              onChange={(e) => setFontPairing(e.value as FontPairingId)}
              className="vittify-select w-full"
            />
          </div>

          <div className="space-y-1.5">
            <label htmlFor="pref-default-route" className="v-type-pill block text-[var(--text-secondary)]">
              Default Route on Login
            </label>
            <Dropdown
              inputId="pref-default-route"
              value={settings.defaultRoute}
              options={ROUTE_OPTIONS}
              onChange={(e) => setDefaultRoute(e.value as AppRouteId)}
              className="vittify-select w-full"
            />
          </div>
        </div>

        {/* Layout Density Segmented Control */}
        <div className="space-y-2">
          <span className="v-type-pill block text-[var(--text-secondary)]">
            Layout Density &amp; Squircle Scale
          </span>
          <div role="group" aria-label="Layout density presets" className="grid gap-2.5 sm:grid-cols-3">
            {(Object.keys(DENSITY_PRESETS) as DensityPresetId[]).map((key) => {
              const item = DENSITY_PRESETS[key]
              const active = settings.density === key
              return (
                <button
                  key={key}
                  type="button"
                  aria-pressed={active}
                  onClick={() => setDensity(key)}
                  className={[
                    'v-tactile v-squircle flex cursor-pointer flex-col gap-0.5 rounded-[var(--radius-badge)] border p-3 text-left transition-colors',
                    active
                      ? 'border-[var(--accent-primary)] bg-[color-mix(in_oklab,var(--accent-primary)_14%,var(--surface-container))]'
                      : 'border-[var(--border-hairline)] bg-[var(--surface-container)] hover:bg-[var(--surface-high)]',
                  ].join(' ')}
                >
                  <span className="v-type-title-row text-[var(--text-primary)]">{item.label}</span>
                  <span className="v-type-caption text-[var(--text-muted)]">{item.description}</span>
                </button>
              )
            })}
          </div>
        </div>

        {/* Custom Accent Seed + Idle Lock */}
        <div className="grid gap-3.5 sm:grid-cols-2">
          <div className="v-squircle flex items-center justify-between gap-3 rounded-[var(--radius-input)] bg-[var(--surface-container)] px-4 py-3">
            <div className="min-w-0">
              <label htmlFor="custom-accent-picker" className="v-type-title-row block text-[var(--text-primary)]">
                Custom Accent Hue
              </label>
              <span className="v-type-caption block font-mono text-[var(--accent-primary)]">
                {effectiveCustomAccent ?? `${activePreset.palette.accent.primary} (Preset)`}
              </span>
            </div>
            <div className="flex items-center gap-2">
              <input
                id="custom-accent-picker"
                type="color"
                value={
                  isValidHexColor(settings.customAccentHex)
                    ? settings.customAccentHex
                    : effectiveCustomAccent ?? activePreset.palette.accent.primary
                }
                onChange={(e) => setCustomAccentHex(e.target.value)}
                aria-label="Pick custom accent color"
                className="h-10 w-10 cursor-pointer rounded-[10px] border border-[var(--border-hairline)] bg-transparent p-0.5"
              />
              {settings.customAccentHex && (
                <button
                  type="button"
                  onClick={() => setCustomAccentHex(null)}
                  className="min-h-10 cursor-pointer rounded-[10px] border-0 bg-[var(--surface-high)] px-2.5 text-xs font-semibold text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
                >
                  Clear
                </button>
              )}
            </div>
          </div>

          <div className="space-y-1.5">
            <label htmlFor="pref-idle-lock" className="v-type-pill flex items-center gap-1.5 text-[var(--text-secondary)]">
              <Sparkles className="h-3.5 w-3.5 text-[var(--accent-primary)]" aria-hidden="true" />
              <span>Idle Auto-Lock Timeout</span>
            </label>
            <Dropdown
              inputId="pref-idle-lock"
              value={settings.idleLockMinutes}
              options={LOCK_OPTIONS}
              onChange={(e) => setIdleLockMinutes(Number(e.value))}
              className="vittify-select w-full"
            />
          </div>
        </div>

        <div className="v-squircle rounded-[var(--radius-input)] bg-[var(--surface-container)] px-4 py-1.5">
          <Switch
            id="settings-remember-host"
            label="Remember local theme & layout on this browser"
            description="Persists your web theme, font pairing, density, and sidebar state locally."
            checked={settings.rememberHost}
            onChange={(checked) => {
              setRememberHost(checked)
              showToast({
                message: checked
                  ? 'Local theme & layout preferences saved on this browser.'
                  : 'Local browser persistence disabled.',
                tone: 'lavender',
              })
            }}
          />
        </div>
      </SurfaceCard>
    </div>
  )
}
