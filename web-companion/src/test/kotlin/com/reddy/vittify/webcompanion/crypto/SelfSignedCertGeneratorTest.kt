package com.reddy.vittify.webcompanion.crypto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.Inet4Address
import java.net.InetAddress
import javax.net.ssl.KeyManagerFactory

class SelfSignedCertGeneratorTest {

    private val generator = SelfSignedCertGenerator()

    @Test
    fun `generates valid verifiable X509 cert with SAN IPv4 and loads into KeyManagerFactory`() {
        val ipv4 = InetAddress.getByName("192.168.1.42") as Inet4Address
        val identity = generator.generateForLanIp(ipv4)

        identity.certificate.verify(identity.certificate.publicKey)
        identity.certificate.checkValidity()

        val sans = identity.certificate.subjectAlternativeNames
            ?.map { it[0] to it[1] }
            .orEmpty()
        assertTrue(sans.any { it.first == 2 && it.second == "vittify.local" })
        assertTrue(sans.any { it.first == 7 && it.second == "192.168.1.42" })

        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
        kmf.init(identity.keyStore, identity.password)
        assertEquals(1, kmf.keyManagers.size)
    }
}
