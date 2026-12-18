import { gcm } from '@noble/ciphers/aes'
import { p256 } from '@noble/curves/p256'
import { hkdf } from '@noble/hashes/hkdf'
import { hmac } from '@noble/hashes/hmac'
import { pbkdf2Async } from '@noble/hashes/pbkdf2'
import { sha256 } from '@noble/hashes/sha256'
import type { EncryptedEnvelope } from '../types/companion'

const encoder = new TextEncoder()
const decoder = new TextDecoder()

// Fixed 26-byte ASN.1 DER SubjectPublicKeyInfo header for EC secp256r1 (P-256) uncompressed keys
const P256_SPKI_PREFIX = new Uint8Array([
  0x30, 0x59, 0x30, 0x13, 0x06, 0x07, 0x2a, 0x86,
  0x48, 0xce, 0x3d, 0x02, 0x01, 0x06, 0x08, 0x2a,
  0x86, 0x48, 0xce, 0x3d, 0x03, 0x01, 0x07, 0x03,
  0x42, 0x00,
])

export function toBase64(bytes: Uint8Array): string {
  let binary = ''
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i])
  }
  return btoa(binary)
}

export function toBase64Url(bytes: Uint8Array): string {
  return toBase64(bytes).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, '')
}

export function fromBase64(b64: string): Uint8Array {
  const binary = atob(b64)
  const out = new Uint8Array(binary.length)
  for (let i = 0; i < binary.length; i++) {
    out[i] = binary.charCodeAt(i)
  }
  return out
}

export function randomBytes(length: number): Uint8Array {
  const bytes = new Uint8Array(length)
  globalThis.crypto.getRandomValues(bytes)
  return bytes
}

export interface EphemeralEcKeyPair {
  privateKey: Uint8Array
  publicKeySpki: Uint8Array
}

export function generateEphemeralEcKeyPair(): EphemeralEcKeyPair {
  const privateKey = p256.utils.randomPrivateKey()
  const rawUncompressed = p256.getPublicKey(privateKey, false)
  const publicKeySpki = new Uint8Array(P256_SPKI_PREFIX.length + rawUncompressed.length)
  publicKeySpki.set(P256_SPKI_PREFIX, 0)
  publicKeySpki.set(rawUncompressed, P256_SPKI_PREFIX.length)
  return { privateKey, publicKeySpki }
}

export function encodeSpkiPublicKeyBase64(publicKeySpki: Uint8Array): string {
  return toBase64(publicKeySpki)
}

export function extractUncompressedPointFromSpki(spkiBase64: string): Uint8Array {
  const der = fromBase64(spkiBase64)
  if (der.length < 65) {
    throw new Error('Invalid server EC public key.')
  }
  const point = der.slice(der.length - 65)
  if (point[0] !== 0x04) {
    throw new Error('Unsupported EC point encoding.')
  }
  return point
}

export function deriveSharedSecret(
  clientPrivateKey: Uint8Array,
  serverPublicKeySpkiB64: string,
): Uint8Array {
  const peerPoint = extractUncompressedPointFromSpki(serverPublicKeySpkiB64)
  const sharedPoint = p256.getSharedSecret(clientPrivateKey, peerPoint, true)
  return sharedPoint.slice(1, 33)
}

export async function derivePsk(
  password: string,
  salt: Uint8Array,
  iterations: number,
): Promise<Uint8Array> {
  return pbkdf2Async(sha256, encoder.encode(password.trim()), salt, {
    c: iterations,
    dkLen: 32,
  })
}

export function deriveHandshakeKeys(
  sharedSecret: Uint8Array,
  psk: Uint8Array,
  clientNonce: Uint8Array,
  serverNonce: Uint8Array,
): { sessionKey: Uint8Array; authKey: Uint8Array } {
  const ikm = new Uint8Array(sharedSecret.length + psk.length)
  ikm.set(sharedSecret, 0)
  ikm.set(psk, sharedSecret.length)

  const salt = new Uint8Array(clientNonce.length + serverNonce.length)
  salt.set(clientNonce, 0)
  salt.set(serverNonce, clientNonce.length)

  const sessionKey = hkdf(
    sha256,
    ikm,
    salt,
    encoder.encode('vittify-session-aes-gcm-v1'),
    32,
  )
  const authKey = hkdf(
    sha256,
    ikm,
    salt,
    encoder.encode('vittify-auth-mac-v1'),
    32,
  )

  return { sessionKey, authKey }
}

export function buildTranscript(
  challengeId: string,
  clientNonceB64: string,
  serverNonceB64: string,
  clientPubB64: string,
  serverPubB64: string,
): Uint8Array {
  return encoder.encode(
    `vittify-web-v1|${challengeId}|${clientNonceB64}|${serverNonceB64}|${clientPubB64}|${serverPubB64}`,
  )
}

export function computeQrFingerprintBase64Url(
  qrId: string,
  clientNonceB64: string,
  serverNonceB64: string,
  clientPubB64: string,
  serverPubB64: string,
): string {
  const input = encoder.encode(
    `vittify-web-qr-v1|${qrId}|${clientNonceB64}|${serverNonceB64}|${clientPubB64}|${serverPubB64}`,
  )
  return toBase64Url(sha256(input).slice(0, 16))
}

export function computeProof(
  authKey: Uint8Array,
  role: 'client' | 'server',
  transcript: Uint8Array,
): string {
  const prefix = encoder.encode(`${role}|`)
  const input = new Uint8Array(prefix.length + transcript.length)
  input.set(prefix, 0)
  input.set(transcript, prefix.length)
  return toBase64(hmac(sha256, authKey, input))
}

export function verifyServerProof(
  authKey: Uint8Array,
  transcript: Uint8Array,
  serverProofB64: string,
): boolean {
  const expected = computeProof(authKey, 'server', transcript)
  if (expected.length !== serverProofB64.length) return false
  let diff = 0
  for (let i = 0; i < expected.length; i++) {
    diff |= expected.charCodeAt(i) ^ serverProofB64.charCodeAt(i)
  }
  return diff === 0
}

export function encryptEnvelope(
  sessionId: string,
  seq: number,
  direction: 'c2s' | 's2c',
  plaintext: string,
  sessionKey: Uint8Array,
): EncryptedEnvelope {
  const iv = randomBytes(12)
  const aad = encoder.encode(`${sessionId}|${seq}|${direction}`)
  const cipher = gcm(sessionKey, iv, aad)
  const ct = cipher.encrypt(encoder.encode(plaintext))

  return {
    sid: sessionId,
    seq,
    iv: toBase64(iv),
    ct: toBase64(ct),
  }
}

export function decryptEnvelope(
  envelope: EncryptedEnvelope,
  direction: 'c2s' | 's2c',
  sessionKey: Uint8Array,
): string {
  const iv = fromBase64(envelope.iv)
  const ct = fromBase64(envelope.ct)
  const aad = encoder.encode(`${envelope.sid}|${envelope.seq}|${direction}`)
  const cipher = gcm(sessionKey, iv, aad)
  const plain = cipher.decrypt(ct)
  return decoder.decode(plain)
}
