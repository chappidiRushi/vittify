export interface HealthResponse {
  service: string
  protocolVersion: number
  deviceName: string
  requiresAuth: boolean
}

export interface AuthChallengeRequest {
  clientEphemeralPubKey: string
  clientNonce: string
}

export interface AuthChallengeResponse {
  challengeId: string
  serverEphemeralPubKey: string
  salt: string
  serverNonce: string
  iterations: number
}

export interface AuthVerifyRequest {
  challengeId: string
  clientProof: string
  clientLabel: string
}

export interface AuthVerifyResponse {
  sessionId: string
  serverProof: string
  expiresInSeconds: number
}

export interface EncryptedEnvelope {
  sid: string
  seq: number
  iv: string
  ct: string
}

export interface WsFramePayload {
  type: 'CONNECTED' | 'PING' | 'PONG' | 'DISCONNECT' | 'ERROR' | string
  timestampEpochMs: number
  dataJson?: string | null
}

export interface CompanionOverviewDto {
  deviceName: string
  accountCount: number
  cardCount: number
  transactionCount: number
  primaryCurrency: string
}

export interface ApiErrorResponse {
  code: string
  message: string
}

export interface ConnectionCredentials {
  baseUrl: string
  password: string
  clientLabel?: string
}

export type ConnectionPhase = 'disconnected' | 'connecting' | 'connected' | 'error'

export type WsStatus = 'offline' | 'connecting' | 'live' | 'reconnecting'
