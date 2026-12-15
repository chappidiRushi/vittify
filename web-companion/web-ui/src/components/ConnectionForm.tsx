import { useState, type FormEvent } from 'react'
import { Button } from 'primereact/button'
import { InputText } from 'primereact/inputtext'
import { Message } from 'primereact/message'
import { Password } from 'primereact/password'
import { ChevronDown, ChevronUp, Lock, Smartphone, Wifi } from 'lucide-react'
import { useCompanion } from '../state/CompanionProvider'
import { FormField } from './FormField'
import { StatusPill } from './StatusPill'
import { SurfaceCard } from './SurfaceCard'

export function ConnectionForm() {
  const { phase, baseUrl, detectedPhone, errorMessage, connect, clearError } = useCompanion()

  const [targetUrl, setTargetUrl] = useState(baseUrl)
  const [showAddressOverride, setShowAddressOverride] = useState(false)
  const [password, setPassword] = useState('')
  const [fieldErrors, setFieldErrors] = useState<{
    targetUrl?: string
    password?: string
  }>({})

  const isConnecting = phase === 'connecting'

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault()
    const nextErrors: typeof fieldErrors = {}
    const cleanUrl = targetUrl.trim().replace(/\/$/, '')

    if (!cleanUrl.startsWith('http://') && !cleanUrl.startsWith('https://')) {
      nextErrors.targetUrl = 'Enter a valid local URL such as http://192.168.1.42:8443.'
    }
    if (password.trim().length < 6) {
      nextErrors.password = 'Enter the pairing password shown in Vittify (at least 6 characters).'
    }

    setFieldErrors(nextErrors)
    if (Object.keys(nextErrors).length > 0) return

    await connect({
      baseUrl: cleanUrl,
      password,
    })
  }

  return (
    <div className="mx-auto max-w-xl space-y-6">
      <SurfaceCard variant="low" className="space-y-6 p-7 sm:p-9">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <StatusPill icon={Wifi} label="Local Wi-Fi Only" tone="teal" />
          <StatusPill icon={Lock} label="ECDH + AES-256-GCM" tone="lavender" />
        </div>

        <div className="space-y-2">
          <h1
            id="main-content"
            tabIndex={-1}
            className="text-2xl font-extrabold tracking-tight text-[var(--text-primary)] sm:text-4xl"
          >
            Unlock Vittify Web
          </h1>
          <p className="text-sm leading-relaxed text-[var(--text-secondary)] sm:text-base">
            Enter the pairing password shown in <strong className="text-[var(--text-primary)]">Settings → Web Companion</strong> on your phone.
          </p>
        </div>

        {detectedPhone && (
          <SurfaceCard variant="container" className="flex items-center gap-3.5 p-4">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-[14px] bg-[var(--accent-mint)]/15 text-[var(--accent-mint)]">
              <Smartphone className="h-5 w-5" aria-hidden="true" />
            </div>
            <div>
              <p className="text-sm font-bold text-[var(--text-primary)]">{detectedPhone.deviceName}</p>
              <p className="text-xs font-mono text-[var(--text-secondary)]">{targetUrl}</p>
            </div>
          </SurfaceCard>
        )}

        {errorMessage && (
          <Message severity="error" text={errorMessage} className="w-full !rounded-[16px]" />
        )}

        <form onSubmit={handleSubmit} className="space-y-5" noValidate>
          <FormField
            id="companion-password"
            label="Pairing Password"
            hint="Displayed on your phone screen while Web Companion is active."
            error={fieldErrors.password}
          >
            {(a11y) => (
              <Password
                inputId={a11y.id}
                value={password}
                onChange={(e) => {
                  setPassword(e.target.value)
                  if (errorMessage) clearError()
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

          <div>
            <button
              type="button"
              aria-expanded={showAddressOverride}
              onClick={() => setShowAddressOverride((v) => !v)}
              className="inline-flex min-h-10 cursor-pointer items-center gap-1.5 border-0 bg-transparent p-0 text-xs font-semibold text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
            >
              {showAddressOverride ? (
                <ChevronUp className="h-4 w-4" aria-hidden="true" />
              ) : (
                <ChevronDown className="h-4 w-4" aria-hidden="true" />
              )}
              <span>Phone address ({targetUrl})</span>
            </button>

            {showAddressOverride && (
              <div className="mt-3">
                <FormField
                  id="companion-url"
                  label="Phone Address"
                  hint="Auto-detected from this page; change only if testing from a dev server."
                  error={fieldErrors.targetUrl}
                >
                  {(a11y) => (
                    <InputText
                      {...a11y}
                      value={targetUrl}
                      onChange={(e) => {
                        setTargetUrl(e.target.value)
                        if (errorMessage) clearError()
                      }}
                      placeholder="http://192.168.1.42:8443"
                      autoComplete="off"
                      className="vittify-input w-full font-mono"
                    />
                  )}
                </FormField>
              </div>
            )}
          </div>

          <Button
            type="submit"
            disabled={isConnecting}
            loading={isConnecting}
            label={isConnecting ? 'Verifying Encrypted Session…' : 'Unlock & Connect'}
            className="v-tactile !min-h-13 !w-full !rounded-[18px] !border-0 !bg-[var(--accent-lavender)] !text-base !font-bold !text-[#0B0B0F]"
          />
        </form>
      </SurfaceCard>
    </div>
  )
}
