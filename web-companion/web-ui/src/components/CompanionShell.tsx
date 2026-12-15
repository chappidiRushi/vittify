import { useState } from 'react'
import { Button } from 'primereact/button'
import { TabPanel, TabView } from 'primereact/tabview'
import { CreditCard, Landmark, LogOut, Receipt, RefreshCw, ShieldCheck, Smartphone, Wifi } from 'lucide-react'
import { useCompanion } from '../state/CompanionProvider'
import { StatusPill, type StatusTone } from './StatusPill'
import { SurfaceCard } from './SurfaceCard'

function mapWsPill(wsStatus: string): { label: string; tone: StatusTone } {
  switch (wsStatus) {
    case 'live':
      return { label: 'Live Sync Active', tone: 'mint' }
    case 'connecting':
      return { label: 'Opening Live Channel', tone: 'lavender' }
    case 'reconnecting':
      return { label: 'Reconnecting Channel', tone: 'amber' }
    default:
      return { label: 'Offline', tone: 'neutral' }
  }
}

export function CompanionShell() {
  const { overview, wsStatus, baseUrl, isRefreshingOverview, refreshOverview, disconnect } =
    useCompanion()
  const [activeTab, setActiveTab] = useState(0)

  const wsPill = mapWsPill(wsStatus)

  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <SurfaceCard variant="low" className="space-y-5">
        <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
          <div className="space-y-2">
            <div className="flex flex-wrap items-center gap-2">
              <StatusPill icon={Wifi} label={wsPill.label} tone={wsPill.tone} />
              <StatusPill icon={ShieldCheck} label="E2E Encrypted" tone="lavender" />
            </div>
            <h1
              id="main-content"
              tabIndex={-1}
              className="text-2xl font-extrabold tracking-tight text-[var(--text-primary)] sm:text-3xl"
            >
              {overview?.deviceName ?? 'Connected Phone'}
            </h1>
            <p className="text-xs text-[var(--text-secondary)]">
              Local session at <span className="font-mono text-[var(--text-primary)]">{baseUrl}</span> ·
              Primary currency <strong className="text-[var(--text-primary)]">{overview?.primaryCurrency ?? 'INR'}</strong>
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <Button
              type="button"
              onClick={() => void refreshOverview()}
              disabled={isRefreshingOverview}
              className="v-tactile !min-h-11 !rounded-[18px] !border-0 !bg-[var(--surface-high)] !px-4 !text-sm !font-semibold !text-[var(--text-primary)]"
            >
              <RefreshCw className={`mr-2 h-4 w-4 ${isRefreshingOverview ? 'animate-spin' : ''}`} aria-hidden="true" />
              <span>Refresh</span>
            </Button>

            <Button
              type="button"
              onClick={() => void disconnect()}
              className="v-tactile !min-h-11 !rounded-[18px] !border-0 !bg-[var(--accent-coral)]/20 !px-4 !text-sm !font-bold !text-[var(--accent-coral)]"
            >
              <LogOut className="mr-2 h-4 w-4" aria-hidden="true" />
              <span>Disconnect</span>
            </Button>
          </div>
        </div>
      </SurfaceCard>

      <TabView
        activeIndex={activeTab}
        onTabChange={(e) => setActiveTab(e.index)}
        className="vittify-tabview"
      >
        <TabPanel header="Overview">
          <div className="grid gap-4 sm:grid-cols-3">
            <SurfaceCard variant="container" className="space-y-2">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold uppercase tracking-wider text-[var(--text-muted)]">
                  Bank Accounts
                </span>
                <Landmark className="h-5 w-5 text-[var(--accent-teal)]" aria-hidden="true" />
              </div>
              <p className="text-3xl font-extrabold tabular-nums text-[var(--text-primary)]">
                {overview?.accountCount ?? 0}
              </p>
              <p className="text-xs text-[var(--text-secondary)]">Accounts &amp; wallets on device</p>
            </SurfaceCard>

            <SurfaceCard variant="container" className="space-y-2">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold uppercase tracking-wider text-[var(--text-muted)]">
                  Cards
                </span>
                <CreditCard className="h-5 w-5 text-[var(--accent-lavender)]" aria-hidden="true" />
              </div>
              <p className="text-3xl font-extrabold tabular-nums text-[var(--text-primary)]">
                {overview?.cardCount ?? 0}
              </p>
              <p className="text-xs text-[var(--text-secondary)]">Debit &amp; credit cards tracked</p>
            </SurfaceCard>

            <SurfaceCard variant="container" className="space-y-2">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold uppercase tracking-wider text-[var(--text-muted)]">
                  Transactions
                </span>
                <Receipt className="h-5 w-5 text-[var(--accent-coral)]" aria-hidden="true" />
              </div>
              <p className="text-3xl font-extrabold tabular-nums text-[var(--text-primary)]">
                {overview?.transactionCount ?? 0}
              </p>
              <p className="text-xs text-[var(--text-secondary)]">Synced through encrypted local bridge</p>
            </SurfaceCard>
          </div>

          <SurfaceCard variant="low" className="mt-4 flex items-center gap-3 p-5">
            <Smartphone className="h-5 w-5 shrink-0 text-[var(--accent-mint)]" aria-hidden="true" />
            <p className="text-sm text-[var(--text-secondary)]">
              Connected directly to your phone over local Wi-Fi with zero certificate prompts and full AES-256-GCM
              payload encryption. Ready for Bank Accounts, Cards, and Transactions CRUD next.
            </p>
          </SurfaceCard>
        </TabPanel>

        <TabPanel header="Bank Accounts">
          <SurfaceCard variant="low" className="space-y-2">
            <h2 className="text-lg font-bold text-[var(--text-primary)]">Bank Accounts &amp; Wallets</h2>
            <p className="text-sm text-[var(--text-secondary)]">
              Ready for account CRUD endpoints (`/api/v1/accounts`) using reusable PrimeReact DataTable &amp; Dialog components.
            </p>
          </SurfaceCard>
        </TabPanel>

        <TabPanel header="Cards">
          <SurfaceCard variant="low" className="space-y-2">
            <h2 className="text-lg font-bold text-[var(--text-primary)]">Debit &amp; Credit Cards</h2>
            <p className="text-sm text-[var(--text-secondary)]">
              Ready for card CRUD endpoints (`/api/v1/cards`) linked to your bank accounts.
            </p>
          </SurfaceCard>
        </TabPanel>

        <TabPanel header="Transactions">
          <SurfaceCard variant="low" className="space-y-2">
            <h2 className="text-lg font-bold text-[var(--text-primary)]">Transactions</h2>
            <p className="text-sm text-[var(--text-secondary)]">
              Ready for transaction timeline, create/edit/delete endpoints (`/api/v1/transactions`), and live WebSocket updates.
            </p>
          </SurfaceCard>
        </TabPanel>
      </TabView>
    </div>
  )
}
