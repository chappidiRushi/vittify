import { useEffect, useMemo, useRef, useState, type FormEvent } from 'react'
import { InputText } from 'primereact/inputtext'
import { Message } from 'primereact/message'
import { Password } from 'primereact/password'
import {
  ChevronDown,
  ChevronUp,
  KeyRound,
  Lock,
  Palette,
  QrCode,
  RefreshCw,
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
import { encodeQrMatrix, qrMatrixToSvgPath } from '../utils/qrCode'
import type { QrPairingSession } from '../types/companion'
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

function formatCountdown(seconds: number): string {
  const clamped = Math.max(0, Math.floor(seconds))
  const mins = Math.floor(clamped / 60)
  const secs = clamped % 60
  return `${mins}:${secs.toString().padStart(2, '0')}`
}

type AuthMode = 'qr' | 'password'

/**
 * Pairing & Login page supporting both WhatsApp-Web-style QR approval and pairing password.
 */
export function PairingPage() {
  const {
    client,
    phase,
    baseUrl,
    detectedPhone,
    errorMessage,
    connect,
    initQrPairing,
    completeQrPairing,
    clearError,
  } = useCompanion()
  const { activePreset, setThemeId } = useVittifyTheme()

  const [authMode, setAuthMode] = useState<AuthMode>('qr')
  const [targetUrl, setTargetUrl] = useState(baseUrl)
  const [showAddressOverride, setShowAddressOverride] = useState(
    () => isLocalDevOrigin() || !isCompleteLanUrl(baseUrl),
  )
  const [rememberMe, setRememberMe] = useState(loadRememberMePreference)
  const rememberMeRef = useRef(rememberMe)
  rememberMeRef.current = rememberMe

  const [password, setPassword] = useState('')
  const [touchedPassword, setTouchedPassword] = useState(false)
  const [fieldErrors, setFieldErrors] = useState<{
    targetUrl?: string
    password?: string
  }>({})

  const [qrSession, setQrSession] = useState<QrPairingSession | null>(null)
  const [qrState, setQrState] = useState<'idle' | 'loading' | 'ready' | 'expired' | 'error'>('idle')
  const [qrError, setQrError] = useState<string | null>(null)
  const [qrRemainingSeconds, setQrRemainingSeconds] = useState(0)
  const [qrRefreshSeq, setQrRefreshSeq] = useState(0)

  const passwordWrapperRef = useRef<HTMLDivElement | null>(null)
  const urlInputRef = useRef<HTMLInputElement | null>(null)
  const isConnecting = phase === 'connecting'

  useEffect(() => {
    document.title = 'Connect | Vittify Web'
  }, [])

  const normalizedTargetUrl = targetUrl.trim().replace(/\/$/, '')
  const canUseTargetUrl = isCompleteLanUrl(normalizedTargetUrl)

  useEffect(() => {
    if (authMode !== 'qr' || phase === 'connected' || phase === 'connecting') {
      return
    }
    if (!canUseTargetUrl) {
      setQrSession(null)
      setQrState('idle')
      setQrError(null)
      return
    }

    let cancelled = false
    let pollTimer: number | null = null
    let tickTimer: number | null = null
    let currentSession: QrPairingSession | null = null

    const stopTimers = () => {
      if (pollTimer !== null) {
        window.clearInterval(pollTimer)
        pollTimer = null
      }
      if (tickTimer !== null) {
        window.clearInterval(tickTimer)
        tickTimer = null
      }
    }

    const startQr = async () => {
      setQrState('loading')
      setQrError(null)
      setQrSession(null)

      try {
        const session = await initQrPairing(normalizedTargetUrl)
        if (cancelled) return
        currentSession = session
        setQrSession(session)
        setQrRemainingSeconds(session.expiresInSeconds)
        setQrState('ready')

        tickTimer = window.setInterval(() => {
          setQrRemainingSeconds((prev) => {
            if (prev <= 1) {
              stopTimers()
              setQrState('expired')
              return 0
            }
            return prev - 1
          })
        }, 1_000)

        let pollInFlight = false
        pollTimer = window.setInterval(() => {
          if (cancelled || pollInFlight || !currentSession) return
          pollInFlight = true
          void client
            .getQrStatus(normalizedTargetUrl, currentSession.qrId)
            .then((statusRes) => {
              if (cancelled || !currentSession) return
              if (statusRes.status === 'EXPIRED') {
                stopTimers()
                setQrRemainingSeconds(0)
                setQrState('expired')
              } else if (statusRes.status === 'APPROVED') {
                stopTimers()
                void completeQrPairing(normalizedTargetUrl, currentSession, rememberMeRef.current)
              }
            })
            .catch(() => {
              // Transient LAN error; keep polling until expired or user refreshes
            })
            .finally(() => {
              pollInFlight = false
            })
        }, 1_500)
      } catch (err) {
        if (cancelled) return
        setQrState('error')
        setQrError(err instanceof Error ? err.message : 'Could not reach your phone for QR pairing.')
      }
    }

    void startQr()

    return () => {
      cancelled = true
      stopTimers()
    }
  }, [authMode, canUseTargetUrl, client, completeQrPairing, initQrPairing, normalizedTargetUrl, phase, qrRefreshSeq])

  const qrSvg = useMemo(() => {
    if (!qrSession) return null
    const matrix = encodeQrMatrix(qrSession.qrPayload)
    return {
      size: matrix.size,
      path: qrMatrixToSvgPath(matrix),
    }
  }, [qrSession])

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
                Scan this QR code or enter the password from <strong className="text-[var(--text-primary)]">Settings → Web Companion</strong>.
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <StatusPill icon={Wifi} label={formatHostDisplay(targetUrl)} tone="teal" />
            <StatusPill icon={Lock} label="ECDH + AES-256-GCM" tone="lavender" />
          </div>

          <div
            className="v-squircle grid grid-cols-2 gap-1 rounded-[var(--radius-input)] bg-[var(--surface-container)] p-1"
            role="tablist"
            aria-label="Sign-in method"
          >
            <button
              type="button"
              role="tab"
              aria-selected={authMode === 'qr'}
              onClick={() => {
                clearError()
                setAuthMode('qr')
              }}
              className={[
                'v-tactile flex min-h-10 cursor-pointer items-center justify-center gap-2 rounded-[var(--radius-badge)] border-0 px-3 text-xs font-bold transition-colors',
                authMode === 'qr'
                  ? 'bg-[var(--surface-low)] text-[var(--text-primary)] shadow-sm'
                  : 'bg-transparent text-[var(--text-secondary)] hover:text-[var(--text-primary)]',
              ].join(' ')}
            >
              <QrCode className="h-4 w-4 text-[var(--accent-primary)]" aria-hidden="true" />
              <span>Scan QR</span>
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={authMode === 'password'}
              onClick={() => {
                clearError()
                setAuthMode('password')
              }}
              className={[
                'v-tactile flex min-h-10 cursor-pointer items-center justify-center gap-2 rounded-[var(--radius-badge)] border-0 px-3 text-xs font-bold transition-colors',
                authMode === 'password'
                  ? 'bg-[var(--surface-low)] text-[var(--text-primary)] shadow-sm'
                  : 'bg-transparent text-[var(--text-secondary)] hover:text-[var(--text-primary)]',
              ].join(' ')}
            >
              <KeyRound className="h-4 w-4 text-[var(--accent-primary)]" aria-hidden="true" />
              <span>Password</span>
            </button>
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

          {authMode === 'qr' ? (
            <div className="space-y-4">
              {!canUseTargetUrl ? (
                <SurfaceCard variant="container" radius="input" padding="standard" className="text-center">
                  <p className="v-type-compact m-0 text-[var(--text-secondary)]">
                    Enter your phone address below (e.g. <code className="font-mono">http://vittify.local:8443</code>) to generate a pairing QR code.
                  </p>
                </SurfaceCard>
              ) : qrState === 'error' ? (
                <SurfaceCard variant="container" radius="input" padding="standard" className="space-y-3 text-center">
                  <p className="v-type-compact m-0 text-[var(--financial-expense)]">
                    {qrError ?? 'Could not initialize QR pairing.'}
                  </p>
                  <VittifyButton
                    type="button"
                    variant="tonal"
                    size="medium"
                    icon={RefreshCw}
                    onClick={() => setQrRefreshSeq((n) => n + 1)}
                  >
                    Try Again
                  </VittifyButton>
                </SurfaceCard>
              ) : (
                <SurfaceCard
                  variant="container"
                  radius="input"
                  padding="standard"
                  className="flex flex-col items-center gap-3.5 text-center"
                >
                  <div className="relative flex h-56 w-56 items-center justify-center rounded-[var(--radius-input)] bg-white p-3.5 shadow-sm">
                    {qrState === 'loading' || !qrSvg ? (
                      <div className="flex flex-col items-center gap-2 text-slate-600">
                        <RefreshCw className="h-6 w-6 animate-spin" aria-hidden="true" />
                        <span className="text-xs font-semibold">Generating QR…</span>
                      </div>
                    ) : (
                      <>
                        <svg
                          viewBox={`-2 -2 ${qrSvg.size + 4} ${qrSvg.size + 4}`}
                          className={[
                            'h-full w-full transition-opacity',
                            qrState === 'expired' ? 'opacity-20' : 'opacity-100',
                          ].join(' ')}
                          role="img"
                          aria-label="Vittify Web pairing QR code"
                        >
                          <rect
                            x={-2}
                            y={-2}
                            width={qrSvg.size + 4}
                            height={qrSvg.size + 4}
                            fill="#ffffff"
                          />
                          <path d={qrSvg.path} fill="#111827" />
                        </svg>
                        {qrState === 'expired' && (
                          <div className="absolute inset-0 flex flex-col items-center justify-center gap-2 rounded-[var(--radius-input)] bg-white/80 p-3">
                            <span className="text-xs font-bold text-slate-900">QR expired</span>
                            <VittifyButton
                              type="button"
                              variant="primary"
                              size="compact"
                              icon={RefreshCw}
                              onClick={() => setQrRefreshSeq((n) => n + 1)}
                            >
                              Refresh QR
                            </VittifyButton>
                          </div>
                        )}
                      </>
                    )}
                  </div>

                  <div className="space-y-1">
                    <p className="v-type-title-row m-0 text-[var(--text-primary)]">
                      {isConnecting
                        ? 'Completing encrypted sign-in…'
                        : qrState === 'expired'
                          ? 'Refresh the QR code to try again'
                          : 'Tap "Scan Browser QR to Sign In" on your phone'}
                    </p>
                    <p className="v-type-caption m-0 font-mono text-[var(--text-secondary)]">
                      {qrState === 'ready'
                        ? `Waiting for approval · Expires in ${formatCountdown(qrRemainingSeconds)}`
                        : qrState === 'loading'
                          ? 'Preparing ephemeral ECDH handshake…'
                          : 'One-time encrypted handshake'}
                    </p>
                  </div>

                  {qrState === 'ready' && !isConnecting && (
                    <button
                      type="button"
                      onClick={() => setQrRefreshSeq((n) => n + 1)}
                      className="inline-flex min-h-9 cursor-pointer items-center gap-1.5 border-0 bg-transparent px-2 text-xs font-semibold text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
                    >
                      <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
                      <span>Generate new QR</span>
                    </button>
                  )}
                </SurfaceCard>
              )}
            </div>
          ) : (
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
          )}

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
                  hint="Use http://vittify.local:8443 or your phone's Wi-Fi IP."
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
                      placeholder="http://vittify.local:8443"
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
        </SurfaceCard>
      </main>
    </div>
  )
}
