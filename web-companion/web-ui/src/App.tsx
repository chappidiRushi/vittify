import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { PrimeReactProvider } from 'primereact/api'
import { CompanionShell } from './components/CompanionShell'
import { ConnectionForm } from './components/ConnectionForm'
import { CompanionProvider, useCompanion } from './state/CompanionProvider'

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      retry: 1,
    },
  },
})

function CompanionWorkspace() {
  const { phase } = useCompanion()
  return (
    <div className="min-h-dvh flex flex-col bg-[var(--surface-canvas)] text-[var(--text-primary)]">
      <header className="border-b border-[var(--divider-subtle)] bg-[var(--surface-canvas)]/90 px-4 py-3.5 sm:px-6">
        <div className="mx-auto flex max-w-6xl items-center justify-between">
          <div className="flex items-center gap-2.5">
            <span className="inline-flex h-8 w-8 items-center justify-center rounded-xl bg-[var(--accent-lavender)] text-sm font-black text-[#0B0B0F]">
              V
            </span>
            <span className="text-base font-extrabold tracking-tight">Vittify Web</span>
          </div>
          <span className="rounded-full bg-[var(--surface-container)] px-3 py-1 text-xs font-semibold text-[var(--text-secondary)]">
            Local Wi-Fi Companion
          </span>
        </div>
      </header>

      <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-10 sm:px-6 lg:py-14">
        {phase === 'connected' ? <CompanionShell /> : <ConnectionForm />}
      </main>
    </div>
  )
}

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <PrimeReactProvider value={{ ripple: true }}>
        <CompanionProvider>
          <CompanionWorkspace />
        </CompanionProvider>
      </PrimeReactProvider>
    </QueryClientProvider>
  )
}
