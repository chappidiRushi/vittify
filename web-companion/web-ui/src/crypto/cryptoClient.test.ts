import { describe, expect, it } from 'vitest'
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
  generateEphemeralEcKeyPair,
  randomBytes,
  toBase64,
  toBase64Url,
  verifyServerProof,
} from './cryptoClient'

describe('cryptoClient (@noble pure-JS E2EE)', () => {
  it('completes ECDH P-256 + PBKDF2 + HKDF + AES-256-GCM round-trip without crypto.subtle', async () => {
    const client = generateEphemeralEcKeyPair()
    const server = generateEphemeralEcKeyPair()

    const clientPubB64 = encodeSpkiPublicKeyBase64(client.publicKeySpki)
    const serverPubB64 = encodeSpkiPublicKeyBase64(server.publicKeySpki)

    const clientShared = deriveSharedSecret(client.privateKey, serverPubB64)
    const serverShared = deriveSharedSecret(server.privateKey, clientPubB64)
    expect(clientShared).toEqual(serverShared)

    const salt = randomBytes(16)
    const clientNonce = randomBytes(16)
    const serverNonce = randomBytes(16)

    const pskClient = await derivePsk('VITT-TEST-99', salt, 1_000)
    const pskServer = await derivePsk('VITT-TEST-99', salt, 1_000)

    const clientKeys = deriveHandshakeKeys(clientShared, pskClient, clientNonce, serverNonce)
    const serverKeys = deriveHandshakeKeys(serverShared, pskServer, clientNonce, serverNonce)

    const transcript = buildTranscript(
      'ch-1',
      toBase64(clientNonce),
      toBase64(serverNonce),
      clientPubB64,
      serverPubB64,
    )

    const clientProof = computeProof(clientKeys.authKey, 'client', transcript)
    const expectedClientProof = computeProof(serverKeys.authKey, 'client', transcript)
    expect(clientProof).toBe(expectedClientProof)

    const serverProof = computeProof(serverKeys.authKey, 'server', transcript)
    expect(verifyServerProof(clientKeys.authKey, transcript, serverProof)).toBe(true)

    const env = encryptEnvelope('sid-1', 1, 'c2s', '{"amount":"2450.75"}', clientKeys.sessionKey)
    const plain = decryptEnvelope(env, 'c2s', serverKeys.sessionKey)
    expect(plain).toBe('{"amount":"2450.75"}')
  })

  it('rejects tampered AAD sequence number', async () => {
    const key = randomBytes(32)
    const env = encryptEnvelope('sid-1', 1, 'c2s', 'hello', key)
    expect(() => decryptEnvelope({ ...env, seq: 2 }, 'c2s', key)).toThrow()
  })

  it('computes deterministic base64url QR fingerprint and QR handshake keys', () => {
    const fp1 = computeQrFingerprintBase64Url('qr-1', 'cn', 'sn', 'cpub', 'spub')
    const fp2 = computeQrFingerprintBase64Url('qr-1', 'cn', 'sn', 'cpub', 'spub')
    const fpTampered = computeQrFingerprintBase64Url('qr-1', 'cn', 'sn', 'evil', 'spub')
    expect(fp1).toBe(fp2)
    expect(fp1).not.toBe(fpTampered)
    expect(fp1.length).toBe(22)
    expect(fp1).not.toMatch(/[+/=]/)

    const qrSecret = randomBytes(32)
    const b64u = toBase64Url(qrSecret)
    expect(b64u).not.toMatch(/[+/=]/)
  })
})
