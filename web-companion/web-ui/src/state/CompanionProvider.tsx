import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import {
  CompanionTransportClient,
  resolveDefaultBaseUrl,
} from '../client/companionClient'
import type {
  CompanionOverviewDto,
  ConnectionCredentials,
  ConnectionPhase,
  HealthResponse,
  WsStatus,
} from '../types/companion'

interface CompanionContextValue {
  client: CompanionTransportClient
  phase: ConnectionPhase
  wsStatus: WsStatus
  baseUrl: string
  detectedPhone: HealthResponse | null
  errorMessage: string | null
  overview: CompanionOverviewDto | null
  isRefreshingOverview: boolean
  connect: (credentials: ConnectionCredentials) => Promise<void>
  disconnect: () => Promise<void>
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
  const queryClient = useQueryClient()

  const [phase, setPhase] = useState<ConnectionPhase>('disconnected')
  const [wsStatus, setWsStatus] = useState<WsStatus>('offline')
  const [baseUrl, setBaseUrl] = useState<string>(resolveDefaultBaseUrl)
  const [errorMessage, setErrorMessage] = useState<string | null>(null)

  useEffect(() => {
    const unsubStatus = client.onWsStatus(setWsStatus)
    const unsubEvents = client.onWsEvent((evt) => {
      if (evt.type === 'DISCONNECT') {
        void client.disconnect(false)
        setPhase('disconnected')
        queryClient.removeQueries({ queryKey: ['companion'] })
      }
    })
    return () => {
      unsubStatus()
      unsubEvents()
      void client.disconnect(false)
    }
  }, [client, queryClient])

  const healthQuery = useQuery({
    queryKey: ['companion', 'health', baseUrl],
    queryFn: () => client.checkHealth(baseUrl),
    retry: false,
  })

  const overviewQuery = useQuery({
    queryKey: ['companion', 'overview'],
    queryFn: () => client.fetchOverview(),
    enabled: phase === 'connected' && client.isAuthenticated(),
  })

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
        queryClient.setQueryData(['companion', 'overview'], overview)
        setPhase('connected')
      } catch (err) {
        setPhase('error')
        setErrorMessage(err instanceof Error ? err.message : 'Could not connect to your phone.')
      }
    },
    [client, queryClient],
  )

  const disconnect = useCallback(async () => {
    await client.disconnect(true)
    queryClient.removeQueries({ queryKey: ['companion'] })
    setPhase('disconnected')
    setErrorMessage(null)
  }, [client, queryClient])

  const refreshOverview = useCallback(async () => {
    await overviewQuery.refetch()
  }, [overviewQuery])

  const clearError = useCallback(() => {
    setErrorMessage(null)
    if (phase === 'error') {
      setPhase('disconnected')
    }
  }, [phase])

  const value = useMemo<CompanionContextValue>(
    () => ({
      client,
      phase,
      wsStatus,
      baseUrl,
      detectedPhone: healthQuery.data ?? null,
      errorMessage,
      overview: overviewQuery.data ?? null,
      isRefreshingOverview: overviewQuery.isFetching,
      connect,
      disconnect,
      refreshOverview,
      clearError,
    }),
    [
      client,
      phase,
      wsStatus,
      baseUrl,
      healthQuery.data,
      errorMessage,
      overviewQuery.data,
      overviewQuery.isFetching,
      connect,
      disconnect,
      refreshOverview,
      clearError,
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
