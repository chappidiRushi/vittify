import { useCallback, useEffect, useRef, useState } from 'react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { PrimeReactProvider } from 'primereact/api'
import { ToastProvider } from './components/overlays/ToastHost'
import { AppShell } from './components/shell/AppShell'
import {
  buildUrlForDestination,
  destinationForRoute,
  parseLocationToDestination,
  type AppDestination,
} from './navigation/router'
import { AccountAuditPage } from './pages/AccountAuditPage'
import { AccountDetailPage } from './pages/AccountDetailPage'
import { AccountsPage } from './pages/AccountsPage'
import { AnalyticsPage } from './pages/AnalyticsPage'
import { BudgetsPage } from './pages/BudgetsPage'
import { HomePage } from './pages/HomePage'
import { PairingPage } from './pages/PairingPage'
import { SettingsPage } from './pages/SettingsPage'
import { ShortcutsPage } from './pages/ShortcutsPage'
import { TransactionsPage } from './pages/TransactionsPage'
import { CompanionProvider, useCompanion } from './state/CompanionProvider'
import { ThemeProvider, useVittifyTheme } from './theme/ThemeProvider'

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      retry: 1,
    },
  },
})

function CompanionRouter() {
  const { phase, isRestoringSession, cancelRestore } = useCompanion()
  const { settings } = useVittifyTheme()
  const [destination, setDestination] = useState<AppDestination>(() =>
    parseLocationToDestination(),
  )
  const prevPhaseRef = useRef(phase)
  const defaultRouteRef = useRef(settings.defaultRoute)
  defaultRouteRef.current = settings.defaultRoute

  const navigate = useCallback((next: AppDestination, replace = false) => {
    setDestination(next)
    const targetUrl = buildUrlForDestination(next)
    const currentUrl = `${window.location.pathname}${window.location.search}`
    if (targetUrl !== currentUrl) {
      if (replace) {
        window.history.replaceState(null, '', targetUrl)
      } else {
        window.history.pushState(null, '', targetUrl)
      }
    }
    window.scrollTo({ top: 0, behavior: 'auto' })
  }, [])

  const goBack = useCallback(() => {
    if (window.history.length > 1) {
      window.history.back()
    } else {
      navigate({ route: 'home' }, true)
    }
  }, [navigate])

  useEffect(() => {
    const onPopState = () => {
      setDestination(parseLocationToDestination())
    }
    window.addEventListener('popstate', onPopState)
    return () => window.removeEventListener('popstate', onPopState)
  }, [])

  useEffect(() => {
    if (prevPhaseRef.current !== 'connected' && phase === 'connected') {
      // Respect explicit deep-link path if user landed directly on /transactions, /accounts/:id, etc.;
      // otherwise navigate to user's configured defaultRoute.
      const current = parseLocationToDestination()
      if (current.route === 'home' && defaultRouteRef.current !== 'home') {
        navigate(destinationForRoute(defaultRouteRef.current), true)
      } else {
        setDestination(current)
      }
    }
    prevPhaseRef.current = phase
  }, [navigate, phase])

  if (phase !== 'connected') {
    if (isRestoringSession) {
      return (
        <div
          className="flex min-h-screen flex-col items-center justify-center gap-3 bg-[var(--surface-lowest)] p-6 text-[var(--text-secondary)]"
          role="status"
          aria-live="polite"
        >
          <span className="v-type-compact font-medium">Restoring encrypted Vittify session…</span>
          <button
            type="button"
            onClick={cancelRestore}
            className="v-tactile min-h-10 cursor-pointer rounded-full border border-[var(--border-hairline)] bg-[var(--surface-container)] px-4 text-xs font-semibold text-[var(--text-primary)] hover:bg-[var(--surface-high)]"
          >
            Back to Login
          </button>
        </div>
      )
    }
    return <PairingPage />
  }

  return (
    <AppShell destination={destination} onNavigate={(dest) => navigate(dest)}>
      {destination.route === 'home' && (
        <HomePage onNavigate={(dest) => navigate(dest)} />
      )}
      {destination.route === 'analytics' && (
        <AnalyticsPage onBack={goBack} onNavigate={(dest) => navigate(dest)} />
      )}
      {destination.route === 'transactions' && (
        <TransactionsPage
          initialEditTxId={destination.editTxId}
          initialCategory={destination.category}
          onConsumeEditParam={() => navigate({ route: 'transactions' }, true)}
        />
      )}
      {destination.route === 'accounts' && (
        <AccountsPage
          onOpenDetail={(targetType, targetId) =>
            navigate({ route: 'account-detail', targetType, targetId })
          }
        />
      )}
      {destination.route === 'account-detail' && (
        <AccountDetailPage
          targetType={destination.targetType}
          targetId={destination.targetId}
          onBack={goBack}
          onOpenAudit={() =>
            navigate({
              route: 'account-audit',
              targetType: destination.targetType,
              targetId: destination.targetId,
            })
          }
        />
      )}
      {destination.route === 'account-audit' && (
        <AccountAuditPage
          targetType={destination.targetType}
          targetId={destination.targetId}
          onBack={goBack}
        />
      )}
      {destination.route === 'budgets' && <BudgetsPage />}
      {destination.route === 'shortcuts' && (
        <ShortcutsPage onNavigate={(dest) => navigate(dest)} />
      )}
      {destination.route === 'settings' && <SettingsPage />}
    </AppShell>
  )
}

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <PrimeReactProvider value={{ ripple: true, appendTo: 'self' }}>
        <ThemeProvider>
          <ToastProvider>
            <CompanionProvider>
              <CompanionRouter />
            </CompanionProvider>
          </ToastProvider>
        </ThemeProvider>
      </PrimeReactProvider>
    </QueryClientProvider>
  )
}
