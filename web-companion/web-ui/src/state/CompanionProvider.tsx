import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { createCompanionApi, type CompanionApi } from '../api/companionApi'
import {
  CompanionTransportClient,
  isCompleteLanUrl,
  resolveDefaultBaseUrl,
} from '../client/companionClient'
import { useVittifyTheme } from '../theme/ThemeProvider'
import type {
  CompanionOverviewDto,
  ConnectionCredentials,
  ConnectionPhase,
  HealthResponse,
  PhoneThemeStateDto,
  QrPairingSession,
  WebCompanionPreferencesDto,
  WsStatus,
} from '../types/companion'

interface CompanionContextValue {
  client: CompanionTransportClient
  api: CompanionApi
  phase: ConnectionPhase
  isRestoringSession: boolean
  wsStatus: WsStatus
  baseUrl: string
  detectedPhone: HealthResponse | null
  errorMessage: string | null
  overview: CompanionOverviewDto | null
  isRefreshingOverview: boolean
  connect: (credentials: ConnectionCredentials) => Promise<void>
  initQrPairing: (baseUrl: string) => Promise<QrPairingSession>
  completeQrPairing: (baseUrl: string, session: QrPairingSession, rememberMe: boolean) => Promise<void>
  disconnect: () => Promise<void>
  cancelRestore: () => void
  refreshOverview: () => Promise<void>
  clearError: () => void
}

const CompanionContext = createContext<CompanionContextValue | null>(null)

export function CompanionProvider({ children }: { children: ReactNode }) {
  const clientRef = useRef<CompanionTransportClient | null>(null)
  if (!clientRef.current) {
    clientRef.current = new CompanionTransportClient()
  }
  const client = clientRef.current
  const api = useMemo(() => createCompanionApi(client), [client])
  const queryClient = useQueryClient()
  const { settings, hydrateFromPhoneSettings, applyLivePhoneTheme, registerRemoteSaver } =
    useVittifyTheme()

  const [phase, setPhase] = useState<ConnectionPhase>('disconnected')
  const [isRestoringSession, setIsRestoringSession] = useState<boolean>(true)
  const [wsStatus, setWsStatus] = useState<WsStatus>('offline')
  const [baseUrl, setBaseUrl] = useState<string>(resolveDefaultBaseUrl)
  const [errorMessage, setErrorMessage] = useState<string | null>(null)

  const saveTimerRef = useRef<number | null>(null)
  const restorePromiseRef = useRef<Promise<{ overview: CompanionOverviewDto; baseUrl: string } | null> | null>(null)

  useEffect(() => {
    if (!restorePromiseRef.current) {
      restorePromiseRef.current = client.restoreSession()
    }

    let cancelled = false
    void restorePromiseRef.current
      .then(async (restored) => {
        if (cancelled || !restored) return
        setBaseUrl(restored.baseUrl)
        queryClient.setQueryData(['companion', 'overview'], restored.overview)
        const bootstrap = await api.getSettings().catch(() => null)
        if (cancelled) return
        if (bootstrap) {
          hydrateFromPhoneSettings(bootstrap)
        }
        setPhase('connected')
      })
      .finally(() => {
        if (!cancelled) setIsRestoringSession(false)
      })

    return () => {
      cancelled = true
    }
  }, [api, client, hydrateFromPhoneSettings, queryClient])

  useEffect(() => {
    if (phase !== 'connected' || !client.isAuthenticated()) {
      registerRemoteSaver(null)
      return
    }
    registerRemoteSaver((prefs: WebCompanionPreferencesDto) => {
      if (saveTimerRef.current !== null) {
        window.clearTimeout(saveTimerRef.current)
      }
      saveTimerRef.current = window.setTimeout(() => {
        void api
          .saveSettings(prefs)
          .then((res) => applyLivePhoneTheme(res.phoneTheme))
          .catch(() => {
            // Silently ignore if connection dropped mid-save
          })
      }, 220)
    })
    return () => {
      if (saveTimerRef.current !== null) {
        window.clearTimeout(saveTimerRef.current)
        saveTimerRef.current = null
      }
      registerRemoteSaver(null)
    }
  }, [api, applyLivePhoneTheme, client, phase, registerRemoteSaver])

  useEffect(() => {
    const unsubStatus = client.onWsStatus(setWsStatus)
    const unsubEvents = client.onWsEvent((evt) => {
      if (evt.type === 'DISCONNECT') {
        void client.disconnect(false)
        setPhase('disconnected')
        queryClient.removeQueries({ queryKey: ['companion'] })
        return
      }
      if (evt.type === 'THEME_CHANGED' && evt.dataJson) {
        try {
          const parsed = JSON.parse(evt.dataJson) as PhoneThemeStateDto
          applyLivePhoneTheme(parsed)
        } catch {
          // Ignore malformed theme push
        }
        return
      }
      if (evt.type === 'DATA_CHANGED') {
        void queryClient.invalidateQueries({ queryKey: ['companion'] })
      }
    })
    const onPageHide = () => {
      client.closeWebSocketOnly()
    }
    window.addEventListener('pagehide', onPageHide)
    return () => {
      unsubStatus()
      unsubEvents()
      window.removeEventListener('pagehide', onPageHide)
    }
  }, [applyLivePhoneTheme, client, queryClient])

  const healthQuery = useQuery({
    queryKey: ['companion', 'health', baseUrl],
    queryFn: () => client.checkHealth(baseUrl),
    enabled: isCompleteLanUrl(baseUrl) && phase !== 'connected',
    retry: false,
  })

  const overviewQuery = useQuery({
    queryKey: ['companion', 'overview'],
    queryFn: () => api.getOverview(),
    enabled: phase === 'connected' && client.isAuthenticated(),
  })

  const finalizeAuthenticatedOverview = useCallback(
    async (targetUrl: string, overview: CompanionOverviewDto) => {
      setBaseUrl(targetUrl)
      queryClient.setQueryData(['companion', 'overview'], overview)

      // Fetch phone-stored web preferences + current Android theme state
      const bootstrap = await api.getSettings().catch(() => null)
      if (bootstrap) {
        hydrateFromPhoneSettings(bootstrap)
      }

      setPhase('connected')
    },
    [api, hydrateFromPhoneSettings, queryClient],
  )

  const connect = useCallback(
    async (credentials: ConnectionCredentials) => {
      const targetUrl = credentials.baseUrl.trim().replace(/\/$/, '')
      setBaseUrl(targetUrl)
      setErrorMessage(null)
      setPhase('connecting')

      try {
        const overview = await client.connect({
          ...credentials,
          baseUrl: targetUrl,
        })
        await finalizeAuthenticatedOverview(targetUrl, overview)
      } catch (err) {
        setPhase('error')
        setErrorMessage(err instanceof Error ? err.message : 'Could not connect to your phone.')
      }
    },
    [client, finalizeAuthenticatedOverview],
  )

  const initQrPairing = useCallback(
    async (rawUrl: string) => {
      const targetUrl = rawUrl.trim().replace(/\/$/, '')
      setBaseUrl(targetUrl)
      return client.initQrPairing(targetUrl)
    },
    [client],
  )

  const completeQrPairing = useCallback(
    async (rawUrl: string, session: QrPairingSession, rememberMe: boolean) => {
      const targetUrl = rawUrl.trim().replace(/\/$/, '')
      setBaseUrl(targetUrl)
      setErrorMessage(null)
      setPhase('connecting')

      try {
        const overview = await session.completeClaim(rememberMe)
        await finalizeAuthenticatedOverview(targetUrl, overview)
      } catch (err) {
        setPhase('error')
        setErrorMessage(err instanceof Error ? err.message : 'Could not complete QR sign-in.')
      }
    },
    [finalizeAuthenticatedOverview],
  )

  const disconnect = useCallback(async () => {
    await client.disconnect(true)
    queryClient.removeQueries({ queryKey: ['companion'] })
    setPhase('disconnected')
    setErrorMessage(null)
  }, [client, queryClient])

  // Idle auto-lock timer when connected
  useEffect(() => {
    if (phase !== 'connected' || settings.idleLockMinutes <= 0) return

    let timeoutId: number | null = null
    const timeoutMs = settings.idleLockMinutes * 60_000

    const resetTimer = () => {
      if (timeoutId !== null) window.clearTimeout(timeoutId)
      timeoutId = window.setTimeout(() => {
        void disconnect()
      }, timeoutMs)
    }

    resetTimer()
    const events: Array<keyof WindowEventMap> = ['pointerdown', 'keydown', 'scroll']
    events.forEach((evt) => window.addEventListener(evt, resetTimer, { passive: true }))
    return () => {
      if (timeoutId !== null) window.clearTimeout(timeoutId)
      events.forEach((evt) => window.removeEventListener(evt, resetTimer))
    }
  }, [disconnect, phase, settings.idleLockMinutes])

  const refreshOverview = useCallback(async () => {
    await queryClient.invalidateQueries({ queryKey: ['companion'] })
  }, [queryClient])

  const clearError = useCallback(() => {
    setErrorMessage(null)
    if (phase === 'error') {
      setPhase('disconnected')
    }
  }, [phase])

  const cancelRestore = useCallback(() => {
    setIsRestoringSession(false)
    void client.disconnect(false)
  }, [client])

  const value = useMemo<CompanionContextValue>(
    () => ({
      client,
      api,
      phase,
      isRestoringSession,
      wsStatus,
      baseUrl,
      detectedPhone: healthQuery.data ?? null,
      errorMessage,
      overview: overviewQuery.data ?? null,
      isRefreshingOverview: overviewQuery.isFetching,
      connect,
      initQrPairing,
      completeQrPairing,
      disconnect,
      cancelRestore,
      refreshOverview,
      clearError,
    }),
    [
      api,
      baseUrl,
      cancelRestore,
      clearError,
      client,
      completeQrPairing,
      connect,
      disconnect,
      errorMessage,
      healthQuery.data,
      initQrPairing,
      isRestoringSession,
      overviewQuery.data,
      overviewQuery.isFetching,
      phase,
      refreshOverview,
      wsStatus,
    ],
  )

  return <CompanionContext.Provider value={value}>{children}</CompanionContext.Provider>
}

export function useCompanion(): CompanionContextValue {
  const ctx = useContext(CompanionContext)
  if (!ctx) {
    throw new Error('useCompanion must be used inside CompanionProvider')
  }
  return ctx
}
