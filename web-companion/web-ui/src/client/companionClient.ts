import {
  buildTranscript,
  computeProof,
  computeQrFingerprintBase64Url,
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
  toBase64Url,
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
  QrAuthInitResponse,
  QrAuthStatusResponse,
  QrPairingSession,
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
  highestRxSeq: number
  seenRxSeqs: Set<number>
  rememberMe: boolean
}

interface PersistedClientSession {
  baseUrl: string
  sessionId: string
  sessionKeyB64: string
  deviceName: string
  txSeq: number
  highestRxSeq: number
  seenRxSeqs: number[]
}

const PERSISTED_SESSION_KEY = 'vittify.web.session.v1'
const REMEMBER_ME_PREF_KEY = 'vittify.web.rememberMe.v1'
const RX_WINDOW_SIZE = 128

export type WsEventHandler = (event: WsFramePayload) => void
export type WsStatusHandler = (status: WsStatus) => void

export function isLocalDevOrigin(): boolean {
  if (typeof window === 'undefined') return false
  const { hostname, port } = window.location
  return hostname === 'localhost' || hostname === '127.0.0.1' || port === '5173'
}

export function resolveDefaultBaseUrl(): string {
  if (typeof window === 'undefined') return 'http://127.0.0.1:8443'
  if (isLocalDevOrigin()) return 'http://192.168.1.'
  return window.location.origin
}

export function isCompleteLanUrl(raw: string): boolean {
  const clean = raw.trim().replace(/\/$/, '')
  if (!clean.startsWith('http://') && !clean.startsWith('https://')) return false
  try {
    const parsed = new URL(clean)
    if (!parsed.hostname || parsed.hostname.endsWith('.')) return false
    const parts = parsed.hostname.split('.')
    if (parts.length === 4 && parts.some((p) => p.length === 0)) return false
    return true
  } catch {
    return false
  }
}

export function loadRememberMePreference(): boolean {
  if (typeof window === 'undefined') return true
  try {
    const raw = window.localStorage.getItem(REMEMBER_ME_PREF_KEY)
    return raw === null ? true : raw === 'true'
  } catch {
    return true
  }
}

export function saveRememberMePreference(rememberMe: boolean): void {
  if (typeof window === 'undefined') return
  try {
    window.localStorage.setItem(REMEMBER_ME_PREF_KEY, String(rememberMe))
  } catch {
    // Ignore storage quota errors
  }
}

function loadPersistedSession(): PersistedClientSession | null {
  if (typeof window === 'undefined') return null
  try {
    const raw = window.localStorage.getItem(PERSISTED_SESSION_KEY)
    if (!raw) return null
    const parsed = JSON.parse(raw) as Partial<PersistedClientSession>
    if (
      typeof parsed.baseUrl !== 'string' ||
      typeof parsed.sessionId !== 'string' ||
      typeof parsed.sessionKeyB64 !== 'string' ||
      typeof parsed.txSeq !== 'number'
    ) {
      return null
    }
    return {
      baseUrl: parsed.baseUrl,
      sessionId: parsed.sessionId,
      sessionKeyB64: parsed.sessionKeyB64,
      deviceName: typeof parsed.deviceName === 'string' ? parsed.deviceName : 'Android Device',
      txSeq: parsed.txSeq,
      highestRxSeq: typeof parsed.highestRxSeq === 'number' ? parsed.highestRxSeq : 0,
      seenRxSeqs: Array.isArray(parsed.seenRxSeqs)
        ? parsed.seenRxSeqs.filter((n): n is number => typeof n === 'number')
        : [],
    }
  } catch {
    return null
  }
}

function savePersistedSession(session: ActiveClientSession): void {
  if (typeof window === 'undefined' || !session.rememberMe) return
  try {
    const minKeep = Math.max(1, session.highestRxSeq - RX_WINDOW_SIZE + 1)
    const payload: PersistedClientSession = {
      baseUrl: session.baseUrl,
      sessionId: session.sessionId,
      sessionKeyB64: toBase64(session.sessionKey),
      deviceName: session.deviceName,
      txSeq: session.txSeq,
      highestRxSeq: session.highestRxSeq,
      seenRxSeqs: Array.from(session.seenRxSeqs).filter((n) => n >= minKeep),
    }
    window.localStorage.setItem(PERSISTED_SESSION_KEY, JSON.stringify(payload))
  } catch {
    // Ignore storage quota errors
  }
}

export function clearPersistedSession(): void {
  if (typeof window === 'undefined') return
  try {
    window.localStorage.removeItem(PERSISTED_SESSION_KEY)
  } catch {
    // Ignore storage errors
  }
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
  private txChain: Promise<unknown> = Promise.resolve()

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
    const rememberMe = Boolean(credentials.rememberMe)
    saveRememberMePreference(rememberMe)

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

    return this.activateAuthenticatedSession({
      baseUrl,
      deviceName: health.deviceName,
      keys,
      transcript,
      verifyRes,
      rememberMe,
    })
  }

  async initQrPairing(rawBaseUrl: string): Promise<QrPairingSession> {
    const baseUrl = rawBaseUrl.trim().replace(/\/$/, '')
    const health = await this.checkHealth(baseUrl)

    const clientPair = generateEphemeralEcKeyPair()
    const clientPubB64 = encodeSpkiPublicKeyBase64(clientPair.publicKeySpki)
    const clientNonce = randomBytes(16)
    const clientNonceB64 = toBase64(clientNonce)
    const qrSecret = randomBytes(32)

    const initRes = await this.postJson<QrAuthInitResponse>(`${baseUrl}/api/v1/auth/qr/init`, {
      clientEphemeralPubKey: clientPubB64,
      clientNonce: clientNonceB64,
    })

    const fp = computeQrFingerprintBase64Url(
      initRes.qrId,
      clientNonceB64,
      initRes.serverNonce,
      clientPubB64,
      initRes.serverEphemeralPubKey,
    )
    const qrPayload = `vittify://web-pair?v=1&id=${encodeURIComponent(initRes.qrId)}&k=${toBase64Url(qrSecret)}&fp=${fp}`

    return {
      qrId: initRes.qrId,
      qrPayload,
      expiresInSeconds: initRes.expiresInSeconds,
      completeClaim: async (rememberMe: boolean) => {
        saveRememberMePreference(rememberMe)
        const sharedSecret = deriveSharedSecret(clientPair.privateKey, initRes.serverEphemeralPubKey)
        const serverNonce = fromBase64(initRes.serverNonce)
        const keys = deriveHandshakeKeys(sharedSecret, qrSecret, clientNonce, serverNonce)

        const transcript = buildTranscript(
          initRes.qrId,
          clientNonceB64,
          initRes.serverNonce,
          clientPubB64,
          initRes.serverEphemeralPubKey,
        )
        const clientProof = computeProof(keys.authKey, 'client', transcript)
        const verifyRes = await this.postJson<AuthVerifyResponse>(`${baseUrl}/api/v1/auth/qr/claim`, {
          qrId: initRes.qrId,
          clientProof,
          clientLabel: detectBrowserLabel(),
        })

        return this.activateAuthenticatedSession({
          baseUrl,
          deviceName: health.deviceName,
          keys,
          transcript,
          verifyRes,
          rememberMe,
        })
      },
    }
  }

  async getQrStatus(rawBaseUrl: string, qrId: string): Promise<QrAuthStatusResponse> {
    const baseUrl = rawBaseUrl.trim().replace(/\/$/, '')
    let response: Response
    try {
      response = await fetch(`${baseUrl}/api/v1/auth/qr/status?qrId=${encodeURIComponent(qrId)}`, {
        method: 'GET',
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
    return (await response.json()) as QrAuthStatusResponse
  }

  private async activateAuthenticatedSession(params: {
    baseUrl: string
    deviceName: string
    keys: { sessionKey: Uint8Array; authKey: Uint8Array }
    transcript: Uint8Array
    verifyRes: AuthVerifyResponse
    rememberMe: boolean
  }): Promise<CompanionOverviewDto> {
    const { baseUrl, deviceName, keys, transcript, verifyRes, rememberMe } = params
    const serverValid = verifyServerProof(keys.authKey, transcript, verifyRes.serverProof)
    if (!serverValid) {
      throw new CompanionClientError(
        'SERVER_AUTH_FAILED',
        'Server proof mismatch. Check that you are connecting to your Vittify phone.',
      )
    }

    this.txChain = Promise.resolve()
    this.session = {
      baseUrl,
      wsBaseUrl: toWsBaseUrl(baseUrl),
      sessionId: verifyRes.sessionId,
      sessionKey: keys.sessionKey,
      deviceName,
      txSeq: 0,
      highestRxSeq: 0,
      seenRxSeqs: new Set<number>(),
      rememberMe,
    }
    if (rememberMe) {
      savePersistedSession(this.session)
    } else {
      clearPersistedSession()
    }

    this.openWebSocket()
    return this.fetchOverview()
  }

  async restoreSession(): Promise<{ overview: CompanionOverviewDto; baseUrl: string } | null> {
    if (!loadRememberMePreference()) {
      clearPersistedSession()
      return null
    }
    const saved = loadPersistedSession()
    if (!saved) return null

    try {
      const wsBaseUrl = toWsBaseUrl(saved.baseUrl)
      this.txChain = Promise.resolve()
      this.session = {
        baseUrl: saved.baseUrl,
        wsBaseUrl,
        sessionId: saved.sessionId,
        sessionKey: fromBase64(saved.sessionKeyB64),
        deviceName: saved.deviceName,
        txSeq: saved.txSeq,
        highestRxSeq: saved.highestRxSeq,
        seenRxSeqs: new Set(saved.seenRxSeqs),
        rememberMe: true,
      }
      const overview = await this.fetchOverview(3_500)
      this.openWebSocket()
      return { overview, baseUrl: saved.baseUrl }
    } catch {
      this.session = null
      clearPersistedSession()
      return null
    }
  }

  closeWebSocketOnly() {
    this.stopHeartbeat()
    if (this.ws) {
      this.ws.onopen = null
      this.ws.onmessage = null
      this.ws.onclose = null
      this.ws.onerror = null
      if (this.ws.readyState === WebSocket.OPEN || this.ws.readyState === WebSocket.CONNECTING) {
        this.ws.close(1000, 'Client closed')
      }
      this.ws = null
    }
    this.setWsStatus('offline')
  }

  async fetchOverview(timeoutMs?: number): Promise<CompanionOverviewDto> {
    return this.requestEncrypted<Record<string, never>, CompanionOverviewDto>(
      'POST',
      '/api/v1/session/overview',
      {},
      timeoutMs,
    )
  }

  private acceptRxSequence(session: ActiveClientSession, seq: number): boolean {
    if (!Number.isFinite(seq) || seq <= 0) return false
    if (session.seenRxSeqs.has(seq)) return false
    if (session.highestRxSeq > 0 && seq <= session.highestRxSeq - RX_WINDOW_SIZE) {
      return false
    }
    session.seenRxSeqs.add(seq)
    if (seq > session.highestRxSeq) {
      session.highestRxSeq = seq
      const minKeep = seq - RX_WINDOW_SIZE + 1
      for (const existing of session.seenRxSeqs) {
        if (existing < minKeep) {
          session.seenRxSeqs.delete(existing)
        }
      }
    }
    return true
  }

  async requestEncrypted<TReq, TRes>(
    method: 'POST' | 'PUT' | 'DELETE',
    path: string,
    body: TReq,
    timeoutMs?: number,
  ): Promise<TRes> {
    const run = async (): Promise<TRes> => {
      const active = this.session
      if (!active) {
        throw new CompanionClientError('NOT_CONNECTED', 'Not connected to a phone session.')
      }

      active.txSeq += 1
      savePersistedSession(active)

      const envelope = encryptEnvelope(
        active.sessionId,
        active.txSeq,
        'c2s',
        JSON.stringify(body),
        active.sessionKey,
      )

      const controller = typeof AbortController !== 'undefined' ? new AbortController() : null
      const timerId =
        controller && timeoutMs && timeoutMs > 0
          ? window.setTimeout(() => controller.abort(), timeoutMs)
          : null

      let response: Response
      try {
        response = await fetch(`${active.baseUrl}${path}`, {
          method,
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify(envelope),
          signal: controller?.signal,
        })
      } catch {
        throw new CompanionClientError(
          'UNREACHABLE',
          'Lost connection to your phone. Make sure Web Companion stays active on Wi-Fi.',
        )
      } finally {
        if (timerId !== null) window.clearTimeout(timerId)
      }

      if (!response.ok) {
        const err = (await response.json().catch(() => null)) as ApiErrorResponse | null
        if (response.status === 401) {
          clearPersistedSession()
          await this.disconnect(false)
        }
        throw new CompanionClientError(
          err?.code ?? 'REQUEST_FAILED',
          err?.message ?? `Request failed (${response.status}).`,
        )
      }

      const resEnvelope = (await response.json()) as EncryptedEnvelope
      if (resEnvelope.sid !== active.sessionId || !this.acceptRxSequence(active, resEnvelope.seq)) {
        throw new CompanionClientError('REPLAY_DETECTED', 'Invalid response sequence.')
      }
      savePersistedSession(active)

      const plaintext = decryptEnvelope(resEnvelope, 's2c', active.sessionKey)
      return JSON.parse(plaintext) as TRes
    }

    const queued = this.txChain.then(run, run)
    this.txChain = queued.catch(() => {})
    return queued
  }

  async disconnect(notifyServer = true): Promise<void> {
    const active = this.session
    this.closeWebSocketOnly()
    clearPersistedSession()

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

    this.closeWebSocketOnly()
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
        if (env.sid !== current.sessionId || !this.acceptRxSequence(current, env.seq)) return
        savePersistedSession(current)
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
      const socket = this.ws
      if (!active || !socket || socket.readyState !== WebSocket.OPEN) return

      const sendPing = async () => {
        const current = this.session
        if (!current || this.ws !== socket || socket.readyState !== WebSocket.OPEN) return
        current.txSeq += 1
        savePersistedSession(current)
        const payload: WsFramePayload = {
          type: 'PING',
          timestampEpochMs: Date.now(),
        }
        const env = encryptEnvelope(
          current.sessionId,
          current.txSeq,
          'c2s',
          JSON.stringify(payload),
          current.sessionKey,
        )
        socket.send(JSON.stringify(env))
      }

      const queued = this.txChain.then(sendPing, sendPing)
      this.txChain = queued.catch(() => {})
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
