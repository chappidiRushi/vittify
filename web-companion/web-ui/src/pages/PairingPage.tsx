import { useEffect, useRef, useState, type FormEvent } from 'react'
import { InputText } from 'primereact/inputtext'
import { Message } from 'primereact/message'
import { Password } from 'primereact/password'
import {
  ChevronDown,
  ChevronUp,
  Lock,
  Palette,
  ShieldCheck,
  Smartphone,
  Wifi,
} from 'lucide-react'
import {
  clearPersistedSession,
  isCompleteLanUrl,
  isLocalDevOrigin,
  loadRememberMePreference,
  saveRememberMePreference,
} from '../client/companionClient'
import { useCompanion } from '../state/CompanionProvider'
import { useVittifyTheme } from '../theme/ThemeProvider'
import { THEME_PRESET_LIST } from '../theme/tokens'
import { FormField } from '../components/ui/FormField'
import { StatusPill } from '../components/ui/StatusPill'
import { SurfaceCard } from '../components/ui/SurfaceCard'
import { Switch } from '../components/ui/Switch'
import { VittifyButton } from '../components/ui/VittifyButton'
import { VittifyMark } from '../components/ui/VittifyMark'

function formatHostDisplay(url: string): string {
  try {
    return new URL(url).host
  } catch {
    return url
  }
}

/**
 * Rewritten Pairing & Login page matching Figma 13:170 (Local Wi-Fi E2EE).
 */
export function PairingPage() {
  const { phase, baseUrl, detectedPhone, errorMessage, connect, clearError } = useCompanion()
  const { activePreset, setThemeId } = useVittifyTheme()

  const [targetUrl, setTargetUrl] = useState(baseUrl)
  const [showAddressOverride, setShowAddressOverride] = useState(
    () => isLocalDevOrigin() || !isCompleteLanUrl(baseUrl),
  )
  const [rememberMe, setRememberMe] = useState(loadRememberMePreference)
  const [password, setPassword] = useState('')
  const [touchedPassword, setTouchedPassword] = useState(false)
  const [fieldErrors, setFieldErrors] = useState<{
    targetUrl?: string
    password?: string
  }>({})

  const passwordWrapperRef = useRef<HTMLDivElement | null>(null)
  const urlInputRef = useRef<HTMLInputElement | null>(null)
  const isConnecting = phase === 'connecting'

  useEffect(() => {
    document.title = 'Connect | Vittify Web'
  }, [])

  const cycleTheme = () => {
    const idx = THEME_PRESET_LIST.findIndex((p) => p.id === activePreset.id)
    const next = THEME_PRESET_LIST[(idx + 1) % THEME_PRESET_LIST.length]
    setThemeId(next.id)
  }

  const validatePassword = (val: string) => {
    if (val.trim().length < 6) {
      return 'Enter the pairing password shown in Vittify (at least 6 characters).'
    }
    return undefined
  }

  const validateUrl = (val: string) => {
    const clean = val.trim().replace(/\/$/, '')
    if (!clean.startsWith('http://') && !clean.startsWith('https://')) {
      return 'Enter a valid local URL such as http://192.168.1.42:8443.'
    }
    return undefined
  }

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault()
    setTouchedPassword(true)

    const pwErr = validatePassword(password)
    const urlErr = validateUrl(targetUrl)
    const nextErrors = { password: pwErr, targetUrl: urlErr }
    setFieldErrors(nextErrors)

    if (pwErr) {
      passwordWrapperRef.current?.querySelector('input')?.focus()
      return
    }
    if (urlErr) {
      setShowAddressOverride(true)
      window.setTimeout(() => urlInputRef.current?.focus(), 0)
      return
    }

    await connect({
      baseUrl: targetUrl.trim().replace(/\/$/, ''),
      password,
      rememberMe,
    })
  }

  return (
    <div className="flex min-h-dvh flex-col bg-[var(--surface-canvas)] text-[var(--text-primary)]">
      <a
        href="#main-content"
        className="v-visually-hidden fixed top-3 left-3 z-50 rounded-[var(--radius-button)] bg-[var(--accent-primary)] px-4 py-2.5 text-sm font-bold text-[var(--text-on-accent)] no-underline"
      >
        Skip to pairing form
      </a>

      <header className="border-b border-[var(--border-hairline)] bg-[var(--surface-canvas)] px-4 py-3.5 sm:px-6">
        <div className="mx-auto flex max-w-6xl items-center justify-between gap-3">
          <div className="flex items-center gap-2.5">
            <VittifyMark size={30} />
            <span className="v-type-title-card font-extrabold text-[var(--text-primary)]">
              Vittify Web
            </span>
          </div>

          <button
            type="button"
            onClick={cycleTheme}
            className="v-tactile v-squircle inline-flex min-h-11 cursor-pointer items-center gap-2 rounded-[var(--radius-button)] border border-[var(--border-hairline)] bg-[var(--surface-low)] px-3.5 text-xs font-semibold text-[var(--text-secondary)] hover:bg-[var(--surface-high)] hover:text-[var(--text-primary)]"
          >
            <Palette className="h-3.5 w-3.5 text-[var(--accent-primary)]" aria-hidden="true" />
            <span>{activePreset.shortName}</span>
          </button>
        </div>
      </header>

      <main
        id="main-content"
        tabIndex={-1}
        className="mx-auto flex w-full max-w-xl flex-1 flex-col justify-center px-4 py-10 outline-none sm:px-6"
      >
        <SurfaceCard variant="low" elevation="standard" radius="platter" padding="expressive" className="space-y-5">
          <div className="flex items-center gap-3">
            <VittifyMark size={36} />
            <div>
              <h1 className="v-type-h1 m-0 text-[var(--text-primary)]">Connect to your phone</h1>
              <p className="v-type-compact m-0 text-[var(--text-secondary)]">
                Enter the password shown in <strong className="text-[var(--text-primary)]">Settings → Web Companion</strong>.
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <StatusPill icon={Wifi} label={formatHostDisplay(targetUrl)} tone="teal" />
            <StatusPill icon={Lock} label="ECDH + AES-256-GCM" tone="lavender" />
          </div>

          {detectedPhone && (
            <SurfaceCard
              variant="container"
              radius="input"
              padding="standard"
              className="flex items-center gap-3.5"
            >
              <div className="v-squircle flex h-10 w-10 shrink-0 items-center justify-center rounded-[var(--radius-badge)] bg-[color-mix(in_oklab,var(--financial-income)_16%,transparent)] text-[var(--financial-income)]">
                <Smartphone className="h-5 w-5" aria-hidden="true" />
              </div>
              <div className="min-w-0">
                <p className="v-type-title-row m-0 truncate text-[var(--text-primary)]">
                  {detectedPhone.deviceName}
                </p>
                <p className="v-type-caption m-0 truncate font-mono text-[var(--text-secondary)]">
                  Protocol v{detectedPhone.protocolVersion} · Ready on local Wi-Fi
                </p>
              </div>
            </SurfaceCard>
          )}

          {errorMessage && (
            <Message severity="error" text={errorMessage} className="w-full !rounded-[var(--radius-input)]" />
          )}

          <form onSubmit={handleSubmit} className="space-y-4" noValidate>
            <div ref={passwordWrapperRef}>
              <FormField
                id="companion-password"
                label="Pairing Password"
                required
                hint="Displayed on your phone while Web Companion is active."
                error={fieldErrors.password}
              >
                {(a11y) => (
                  <Password
                    inputId={a11y.id}
                    value={password}
                    onChange={(e) => {
                      const next = e.target.value
                      setPassword(next)
                      if (errorMessage) clearError()
                      if (fieldErrors.password && !validatePassword(next)) {
                        setFieldErrors((prev) => ({ ...prev, password: undefined }))
                      }
                    }}
                    onBlur={() => {
                      if (touchedPassword || password.length > 0) {
                        setFieldErrors((prev) => ({ ...prev, password: validatePassword(password) }))
                      }
                    }}
                    feedback={false}
                    toggleMask
                    placeholder="XXXX-XXXX-XX"
                    inputClassName="vittify-input w-full font-mono"
                    className="w-full"
                    aria-describedby={a11y['aria-describedby']}
                    aria-invalid={a11y['aria-invalid']}
                    autoComplete="current-password"
                    required
                  />
                )}
              </FormField>
            </div>

            <div className="v-squircle rounded-[var(--radius-input)] bg-[var(--surface-container)] px-3.5 py-1">
              <Switch
                id="remember-me-switch"
                label="Remember me"
                description="Keep this encrypted session signed in across page refreshes."
                checked={rememberMe}
                onChange={(checked) => {
                  setRememberMe(checked)
                  saveRememberMePreference(checked)
                  if (!checked) {
                    clearPersistedSession()
                  }
                }}
              />
            </div>

            <div>
              <button
                type="button"
                aria-expanded={showAddressOverride}
                onClick={() => setShowAddressOverride((v) => !v)}
                className="inline-flex min-h-11 cursor-pointer items-center gap-1.5 border-0 bg-transparent p-0 text-xs font-semibold text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
              >
                {showAddressOverride ? (
                  <ChevronUp className="h-4 w-4" aria-hidden="true" />
                ) : (
                  <ChevronDown className="h-4 w-4" aria-hidden="true" />
                )}
                <span>Phone address ({formatHostDisplay(targetUrl)})</span>
              </button>

              {showAddressOverride && (
                <div className="mt-2">
                  <FormField
                    id="companion-url"
                    label="Phone Address"
                    hint="Auto-detected from this origin; change only when pointing to another LAN device."
                    error={fieldErrors.targetUrl}
                  >
                    {(a11y) => (
                      <InputText
                        {...a11y}
                        ref={urlInputRef}
                        value={targetUrl}
                        onChange={(e) => {
                          const next = e.target.value
                          setTargetUrl(next)
                          if (errorMessage) clearError()
                          if (fieldErrors.targetUrl && !validateUrl(next)) {
                            setFieldErrors((prev) => ({ ...prev, targetUrl: undefined }))
                          }
                        }}
                        onBlur={() =>
                          setFieldErrors((prev) => ({ ...prev, targetUrl: validateUrl(targetUrl) }))
                        }
                        placeholder="http://192.168.1.42:8443"
                        autoComplete="off"
                        autoCapitalize="none"
                        autoCorrect="off"
                        spellCheck={false}
                        className="vittify-input w-full font-mono"
                      />
                    )}
                  </FormField>
                </div>
              )}
            </div>

            <VittifyButton
              type="submit"
              variant="primary"
              size="hero"
              fullWidth
              loading={isConnecting}
              icon={ShieldCheck}
            >
              {isConnecting ? 'Verifying Encrypted Session…' : 'Connect'}
            </VittifyButton>
          </form>
        </SurfaceCard>
      </main>
    </div>
  )
}
