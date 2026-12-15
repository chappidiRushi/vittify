import {
  buildTranscript,
  computeProof,
  decryptEnvelope,
  deriveHandshakeKeys,
  derivePsk,
  deriveSharedSecret,
  encodeSpkiPublicKeyBase64,
  encryptEnvelope,
  fromBase64,
  generateEphemeralEcKeyPair,
  randomBytes,
  toBase64,
  verifyServerProof,
} from '../crypto/cryptoClient'
import type {
  ApiErrorResponse,
  AuthChallengeResponse,
  AuthVerifyResponse,
  CompanionOverviewDto,
  ConnectionCredentials,
  EncryptedEnvelope,
  HealthResponse,
  WsFramePayload,
  WsStatus,
} from '../types/companion'

export class CompanionClientError extends Error {
  readonly code: string

  constructor(code: string, message: string) {
    super(message)
    this.code = code
  }
}

interface ActiveClientSession {
  baseUrl: string
  wsBaseUrl: string
  sessionId: string
  sessionKey: Uint8Array
  deviceName: string
  txSeq: number
  lastRxSeq: number
}

export type WsEventHandler = (event: WsFramePayload) => void
export type WsStatusHandler = (status: WsStatus) => void

export function resolveDefaultBaseUrl(): string {
  if (typeof window === 'undefined') return 'http://127.0.0.1:8443'
  return window.location.origin
}

function toWsBaseUrl(httpBaseUrl: string): string {
  const url = new URL(httpBaseUrl)
  const wsProtocol = url.protocol === 'https:' ? 'wss:' : 'ws:'
  return `${wsProtocol}//${url.host}`
}

/**
 * Generic encrypted HTTP + WebSocket transport client for Vittify Web Companion.
 * Uses pure-JS @noble cryptography so E2EE works over plain http://<lan-ip>:<port>.
 */
export class CompanionTransportClient {
  private session: ActiveClientSession | null = null
  private ws: WebSocket | null = null
  private heartbeatTimer: number | null = null
  private eventListeners = new Set<WsEventHandler>()
  private statusListeners = new Set<WsStatusHandler>()
  private wsStatus: WsStatus = 'offline'

  isAuthenticated(): boolean {
    return this.session !== null
  }

  onWsEvent(handler: WsEventHandler): () => void {
    this.eventListeners.add(handler)
    return () => this.eventListeners.delete(handler)
  }

  onWsStatus(handler: WsStatusHandler): () => void {
    this.statusListeners.add(handler)
    handler(this.wsStatus)
    return () => this.statusListeners.delete(handler)
  }

  async checkHealth(baseUrl: string): Promise<HealthResponse> {
    const cleanBase = baseUrl.replace(/\/$/, '')
    let response: Response
    try {
      response = await fetch(`${cleanBase}/api/v1/health`, { method: 'GET' })
    } catch {
      throw new CompanionClientError(
        'UNREACHABLE',
        `Could not reach ${cleanBase}. Check that your phone's Web Companion is running on the same Wi-Fi.`,
      )
    }

    if (!response.ok) {
      throw new CompanionClientError('HEALTH_FAILED', `Phone returned HTTP ${response.status}.`)
    }
    return (await response.json()) as HealthResponse
  }

  async connect(credentials: ConnectionCredentials): Promise<CompanionOverviewDto> {
    const baseUrl = credentials.baseUrl.trim().replace(/\/$/, '')
    const wsBaseUrl = toWsBaseUrl(baseUrl)

    const health = await this.checkHealth(baseUrl)

    const clientPair = generateEphemeralEcKeyPair()
    const clientPubB64 = encodeSpkiPublicKeyBase64(clientPair.publicKeySpki)
    const clientNonce = randomBytes(16)
    const clientNonceB64 = toBase64(clientNonce)

    const challengeRes = await this.postJson<AuthChallengeResponse>(
      `${baseUrl}/api/v1/auth/challenge`,
      {
        clientEphemeralPubKey: clientPubB64,
        clientNonce: clientNonceB64,
      },
    )

    const sharedSecret = deriveSharedSecret(clientPair.privateKey, challengeRes.serverEphemeralPubKey)
    const salt = fromBase64(challengeRes.salt)
    const serverNonce = fromBase64(challengeRes.serverNonce)
    const psk = await derivePsk(credentials.password, salt, challengeRes.iterations)
    const keys = deriveHandshakeKeys(sharedSecret, psk, clientNonce, serverNonce)

    const transcript = buildTranscript(
      challengeRes.challengeId,
      clientNonceB64,
      challengeRes.serverNonce,
      clientPubB64,
      challengeRes.serverEphemeralPubKey,
    )
    const clientProof = computeProof(keys.authKey, 'client', transcript)

    const label = credentials.clientLabel?.trim() || detectBrowserLabel()
    const verifyRes = await this.postJson<AuthVerifyResponse>(`${baseUrl}/api/v1/auth/verify`, {
      challengeId: challengeRes.challengeId,
      clientProof,
      clientLabel: label,
    })

    const serverValid = verifyServerProof(keys.authKey, transcript, verifyRes.serverProof)
    if (!serverValid) {
      throw new CompanionClientError(
        'SERVER_AUTH_FAILED',
        'Server proof mismatch. Check that you are connecting to your Vittify phone.',
      )
    }

    this.session = {
      baseUrl,
      wsBaseUrl,
      sessionId: verifyRes.sessionId,
      sessionKey: keys.sessionKey,
      deviceName: health.deviceName,
      txSeq: 0,
      lastRxSeq: 0,
    }

    this.openWebSocket()
    return this.fetchOverview()
  }

  async fetchOverview(): Promise<CompanionOverviewDto> {
    return this.requestEncrypted<Record<string, never>, CompanionOverviewDto>(
      'POST',
      '/api/v1/session/overview',
      {},
    )
  }

  async requestEncrypted<TReq, TRes>(
    method: 'POST' | 'PUT' | 'DELETE',
    path: string,
    body: TReq,
  ): Promise<TRes> {
    const active = this.session
    if (!active) {
      throw new CompanionClientError('NOT_CONNECTED', 'Not connected to a phone session.')
    }

    active.txSeq += 1
    const envelope = encryptEnvelope(
      active.sessionId,
      active.txSeq,
      'c2s',
      JSON.stringify(body),
      active.sessionKey,
    )

    const response = await fetch(`${active.baseUrl}${path}`, {
      method,
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(envelope),
    })

    if (!response.ok) {
      const err = (await response.json().catch(() => null)) as ApiErrorResponse | null
      if (response.status === 401) {
        await this.disconnect(false)
      }
      throw new CompanionClientError(
        err?.code ?? 'REQUEST_FAILED',
        err?.message ?? `Request failed (${response.status}).`,
      )
    }

    const resEnvelope = (await response.json()) as EncryptedEnvelope
    if (resEnvelope.sid !== active.sessionId || resEnvelope.seq <= active.lastRxSeq) {
      throw new CompanionClientError('REPLAY_DETECTED', 'Invalid response sequence.')
    }
    active.lastRxSeq = resEnvelope.seq

    const plaintext = decryptEnvelope(resEnvelope, 's2c', active.sessionKey)
    return JSON.parse(plaintext) as TRes
  }

  async disconnect(notifyServer = true): Promise<void> {
    const active = this.session
    this.stopHeartbeat()
    if (this.ws) {
      this.ws.close(1000, 'Client disconnected')
      this.ws = null
    }
    this.setWsStatus('offline')

    if (notifyServer && active) {
      try {
        active.txSeq += 1
        const env = encryptEnvelope(
          active.sessionId,
          active.txSeq,
          'c2s',
          JSON.stringify({ action: 'logout' }),
          active.sessionKey,
        )
        await fetch(`${active.baseUrl}/api/v1/auth/logout`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify(env),
        })
      } catch {
        // Best-effort server logout
      }
    }
    this.session = null
  }

  private openWebSocket() {
    const active = this.session
    if (!active) return

    this.setWsStatus('connecting')
    const socket = new WebSocket(
      `${active.wsBaseUrl}/api/v1/ws?sid=${encodeURIComponent(active.sessionId)}`,
    )
    this.ws = socket

    socket.onopen = () => {
      this.setWsStatus('live')
      this.startHeartbeat()
    }

    socket.onmessage = (event) => {
      const current = this.session
      if (!current || typeof event.data !== 'string') return
      try {
        const env = JSON.parse(event.data) as EncryptedEnvelope
        if (env.sid !== current.sessionId || env.seq <= current.lastRxSeq) return
        current.lastRxSeq = env.seq
        const plaintext = decryptEnvelope(env, 's2c', current.sessionKey)
        const payload = JSON.parse(plaintext) as WsFramePayload
        this.eventListeners.forEach((listener) => listener(payload))
      } catch {
        // Ignore malformed frames
      }
    }

    socket.onclose = () => {
      this.stopHeartbeat()
      this.setWsStatus(this.session ? 'reconnecting' : 'offline')
    }

    socket.onerror = () => {
      this.setWsStatus(this.session ? 'reconnecting' : 'offline')
    }
  }

  private startHeartbeat() {
    this.stopHeartbeat()
    this.heartbeatTimer = window.setInterval(() => {
      const active = this.session
      if (!active || !this.ws || this.ws.readyState !== WebSocket.OPEN) return
      try {
        active.txSeq += 1
        const payload: WsFramePayload = {
          type: 'PING',
          timestampEpochMs: Date.now(),
        }
        const env = encryptEnvelope(
          active.sessionId,
          active.txSeq,
          'c2s',
          JSON.stringify(payload),
          active.sessionKey,
        )
        this.ws.send(JSON.stringify(env))
      } catch {
        // Ignore send errors on closing socket
      }
    }, 20_000)
  }

  private stopHeartbeat() {
    if (this.heartbeatTimer !== null) {
      window.clearInterval(this.heartbeatTimer)
      this.heartbeatTimer = null
    }
  }

  private setWsStatus(status: WsStatus) {
    this.wsStatus = status
    this.statusListeners.forEach((fn) => fn(status))
  }

  private async postJson<T>(url: string, body: unknown): Promise<T> {
    let response: Response
    try {
      response = await fetch(url, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(body),
      })
    } catch {
      throw new CompanionClientError(
        'UNREACHABLE',
        'Network error reaching your phone. Verify both devices are on the same Wi-Fi.',
      )
    }

    if (!response.ok) {
      const err = (await response.json().catch(() => null)) as ApiErrorResponse | null
      throw new CompanionClientError(
        err?.code ?? 'HTTP_ERROR',
        err?.message ?? `Request failed (${response.status}).`,
      )
    }
    return (await response.json()) as T
  }
}

function detectBrowserLabel(): string {
  if (typeof navigator === 'undefined') return 'Web Browser'
  const ua = navigator.userAgent
  if (ua.includes('Edg/')) return 'Edge Desktop'
  if (ua.includes('Firefox/')) return 'Firefox Desktop'
  if (ua.includes('Chrome/')) return 'Chrome Desktop'
  if (ua.includes('Safari/')) return 'Safari Desktop'
  return 'Web Browser'
}
