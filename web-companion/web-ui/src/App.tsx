import { useEffect, useRef, useState } from 'react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { PrimeReactProvider } from 'primereact/api'
import { ToastProvider } from './components/overlays/ToastHost'
import { AppShell } from './components/shell/AppShell'
import { AccountsPage } from './pages/AccountsPage'
import { BudgetsPage } from './pages/BudgetsPage'
import { HomePage } from './pages/HomePage'
import { PairingPage } from './pages/PairingPage'
import { SettingsPage } from './pages/SettingsPage'
import { ShortcutsPage } from './pages/ShortcutsPage'
import { TransactionsPage } from './pages/TransactionsPage'
import { CompanionProvider, useCompanion } from './state/CompanionProvider'
import type { AppRouteId } from './theme/settingsStore'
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
  const { phase } = useCompanion()
  const { settings } = useVittifyTheme()
  const [route, setRoute] = useState<AppRouteId>(settings.defaultRoute)
  const prevPhaseRef = useRef(phase)
  const defaultRouteRef = useRef(settings.defaultRoute)
  defaultRouteRef.current = settings.defaultRoute

  useEffect(() => {
    if (prevPhaseRef.current !== 'connected' && phase === 'connected') {
      setRoute(defaultRouteRef.current)
    }
    prevPhaseRef.current = phase
  }, [phase])

  if (phase !== 'connected') {
    return <PairingPage />
  }

  return (
    <AppShell activeRoute={route} onNavigate={setRoute}>
      {route === 'home' && <HomePage onNavigate={setRoute} />}
      {route === 'transactions' && <TransactionsPage onNavigate={setRoute} />}
      {route === 'accounts' && <AccountsPage onNavigate={setRoute} />}
      {route === 'budgets' && <BudgetsPage onNavigate={setRoute} />}
      {route === 'shortcuts' && <ShortcutsPage />}
      {route === 'settings' && <SettingsPage />}
    </AppShell>
  )
}

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <PrimeReactProvider value={{ ripple: true }}>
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
