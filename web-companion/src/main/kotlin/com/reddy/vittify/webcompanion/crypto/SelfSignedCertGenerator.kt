package com.reddy.vittify.webcompanion.crypto

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.net.Inet4Address
import java.nio.charset.StandardCharsets
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Generates an on-device self-signed ECDSA P-256 X.509 v3 certificate in PKCS#12
 * format without requiring external BouncyCastle dependencies.
 */
@Singleton
class SelfSignedCertGenerator @Inject constructor() {

    companion object {
        const val DEFAULT_ALIAS = "vittify-web-companion"
        private const val VALIDITY_DAYS = 365L
    }

    data class GeneratedTlsIdentity(
        val keyStore: KeyStore,
        val alias: String,
        val password: CharArray,
        val certificate: X509Certificate,
    )

    fun generateForLanIp(
        ipv4Address: Inet4Address,
        keyStorePassword: CharArray = "vittify-local-tls".toCharArray(),
    ): GeneratedTlsIdentity {
        val keyPair = generateEcKeyPair()
        val now = System.currentTimeMillis()
        val notBefore = Date(now - 60_000L)
        val notAfter = Date(now + VALIDITY_DAYS * 86_400_000L)
        val serial = BigInteger(127, SecureRandom()).abs().max(BigInteger.ONE)

        val tbs = buildTbsCertificate(
            serial = serial,
            notBefore = notBefore,
            notAfter = notAfter,
            subjectPublicKeyInfo = keyPair.public.encoded,
            ipv4Bytes = ipv4Address.address,
        )

        val signer = Signature.getInstance("SHA256withECDSA")
        signer.initSign(keyPair.private)
        signer.update(tbs)
        val sigBytes = signer.sign()

        val certDer = derSequence(
            tbs,
            ecdsaSha256AlgorithmId(),
            derBitString(sigBytes),
        )

        val cert = CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(certDer)) as X509Certificate

        val keyStore = KeyStore.getInstance("PKCS12").apply {
            load(null, null)
            setKeyEntry(DEFAULT_ALIAS, keyPair.private, keyStorePassword, arrayOf(cert))
        }

        return GeneratedTlsIdentity(
            keyStore = keyStore,
            alias = DEFAULT_ALIAS,
            password = keyStorePassword,
            certificate = cert,
        )
    }

    private fun generateEcKeyPair(): KeyPair {
        val gen = KeyPairGenerator.getInstance("EC")
        gen.initialize(ECGenParameterSpec("secp256r1"), SecureRandom())
        return gen.generateKeyPair()
    }

    private fun buildTbsCertificate(
        serial: BigInteger,
        notBefore: Date,
        notAfter: Date,
        subjectPublicKeyInfo: ByteArray,
        ipv4Bytes: ByteArray,
    ): ByteArray {
        val version = derTaggedExplicit(0, derInteger(BigInteger.valueOf(2)))
        val serialDer = derInteger(serial)
        val sigAlg = ecdsaSha256AlgorithmId()
        val name = buildCommonName("Vittify Local Companion")
        val validity = derSequence(derUtcTime(notBefore), derUtcTime(notAfter))
        val extensions = derTaggedExplicit(
            3,
            derSequence(
                buildBasicConstraintsExtension(),
                buildKeyUsageExtension(),
                buildExtendedKeyUsageExtension(),
                buildSanExtension(ipv4Bytes),
            ),
        )

        return derSequence(
            version,
            serialDer,
            sigAlg,
            name, // issuer
            validity,
            name, // subject
            subjectPublicKeyInfo,
            extensions,
        )
    }

    private fun ecdsaSha256AlgorithmId(): ByteArray =
        derSequence(derOid(intArrayOf(1, 2, 840, 10045, 4, 3, 2)))

    private fun buildCommonName(cn: String): ByteArray {
        val attr = derSequence(
            derOid(intArrayOf(2, 5, 4, 3)),
            derUtf8String(cn),
        )
        return derSequence(derSet(attr))
    }

    private fun buildBasicConstraintsExtension(): ByteArray = derSequence(
        derOid(intArrayOf(2, 5, 29, 19)),
        derBooleanTrue(),
        derOctetString(derSequence()),
    )

    private fun buildKeyUsageExtension(): ByteArray = derSequence(
        derOid(intArrayOf(2, 5, 29, 15)),
        derBooleanTrue(),
        // digitalSignature (bit 0) + keyEncipherment (bit 2) -> 0b1010_0000 = 0xA0, unused bits = 5
        derOctetString(derBitString(byteArrayOf(0xA0.toByte()), unusedBits = 5)),
    )

    private fun buildExtendedKeyUsageExtension(): ByteArray = derSequence(
        derOid(intArrayOf(2, 5, 29, 37)),
        derOctetString(
            derSequence(
                derOid(intArrayOf(1, 3, 6, 1, 5, 5, 7, 3, 1)), // id-kp-serverAuth
            ),
        ),
    )

    private fun buildSanExtension(ipv4Bytes: ByteArray): ByteArray {
        val dnsName = derTaggedPrimitive(2, "vittify.local".toByteArray(StandardCharsets.US_ASCII))
        val ipAddress = derTaggedPrimitive(7, ipv4Bytes)
        return derSequence(
            derOid(intArrayOf(2, 5, 29, 17)),
            derOctetString(derSequence(dnsName, ipAddress)),
        )
    }

    private fun derUtcTime(date: Date): ByteArray {
        val fmt = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return derTag(0x17, fmt.format(date).toByteArray(StandardCharsets.US_ASCII))
    }

    private fun derBooleanTrue(): ByteArray = derTag(0x01, byteArrayOf(0xFF.toByte()))

    private fun derInteger(value: BigInteger): ByteArray = derTag(0x02, value.toByteArray())

    private fun derBitString(bytes: ByteArray, unusedBits: Int = 0): ByteArray {
        val content = ByteArray(bytes.size + 1)
        content[0] = unusedBits.toByte()
        System.arraycopy(bytes, 0, content, 1, bytes.size)
        return derTag(0x03, content)
    }

    private fun derOctetString(bytes: ByteArray): ByteArray = derTag(0x04, bytes)

    private fun derUtf8String(text: String): ByteArray =
        derTag(0x0C, text.toByteArray(StandardCharsets.UTF_8))

    private fun derSequence(vararg children: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        children.forEach { out.write(it) }
        return derTag(0x30, out.toByteArray())
    }

    private fun derSet(vararg children: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        children.forEach { out.write(it) }
        return derTag(0x31, out.toByteArray())
    }

    private fun derTaggedExplicit(tagNumber: Int, inner: ByteArray): ByteArray =
        derTag(0xA0 or tagNumber, inner)

    private fun derTaggedPrimitive(tagNumber: Int, inner: ByteArray): ByteArray =
        derTag(0x80 or tagNumber, inner)

    private fun derOid(parts: IntArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(parts[0] * 40 + parts[1])
        for (i in 2 until parts.size) {
            encodeOidComponent(out, parts[i])
        }
        return derTag(0x06, out.toByteArray())
    }

    private fun encodeOidComponent(out: ByteArrayOutputStream, value: Int) {
        if (value == 0) {
            out.write(0)
            return
        }
        val stack = IntArray(6)
        var count = 0
        var v = value
        while (v > 0) {
            stack[count++] = v and 0x7F
            v = v ushr 7
        }
        for (i in count - 1 downTo 0) {
            val b = stack[i] or if (i > 0) 0x80 else 0
            out.write(b)
        }
    }

    private fun derTag(tag: Int, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(tag)
        val len = content.size
        when {
            len < 128 -> out.write(len)
            len <= 0xFF -> {
                out.write(0x81)
                out.write(len)
            }
            len <= 0xFFFF -> {
                out.write(0x82)
                out.write((len ushr 8) and 0xFF)
                out.write(len and 0xFF)
            }
            else -> {
                out.write(0x83)
                out.write((len ushr 16) and 0xFF)
                out.write((len ushr 8) and 0xFF)
                out.write(len and 0xFF)
            }
        }
        out.write(content)
        return out.toByteArray()
    }
}
