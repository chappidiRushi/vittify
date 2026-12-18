package com.reddy.vittify.webcompanion.network

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.nio.charset.StandardCharsets

class MdnsPacketCodecTest {

    private fun buildQueryPacket(
        hostname: String,
        qtype: Int = 1,
        qclass: Int = 1,
        transactionId: Int = 0x1234,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        out.write((transactionId ushr 8) and 0xFF)
        out.write(transactionId and 0xFF)
        out.write(0x00) // Flags QR=0
        out.write(0x00)
        out.write(0x00)
        out.write(0x01) // QDCOUNT = 1
        out.write(byteArrayOf(0, 0, 0, 0, 0, 0))
        for (label in hostname.trimEnd('.').split('.')) {
            val b = label.toByteArray(StandardCharsets.UTF_8)
            out.write(b.size)
            out.write(b)
        }
        out.write(0)
        out.write((qtype ushr 8) and 0xFF)
        out.write(qtype and 0xFF)
        out.write((qclass ushr 8) and 0xFF)
        out.write(qclass and 0xFF)
        return out.toByteArray()
    }

    @Test
    fun `parses A query for vittify local case-insensitively and handles QU bit`() {
        val packet = buildQueryPacket("Vittify.LOCAL", qtype = 1, qclass = 0x8001, transactionId = 0x4242)
        val parsed = MdnsPacketCodec.parseQuery(packet)
        assertNotNull(parsed)
        assertTrue(parsed!!.isQuery)
        assertEquals(0x4242, parsed.transactionId)

        val match = MdnsPacketCodec.findMatchingQuestion(parsed, "vittify.local")
        assertNotNull(match)
        assertEquals("vittify.local", match!!.qname)
        assertTrue(match.unicastRequested)
        assertEquals(1, match.qclass)
    }

    @Test
    fun `ignores non-matching hostnames and AAAA-only queries`() {
        val otherHost = MdnsPacketCodec.parseQuery(buildQueryPacket("printer.local", qtype = 1))!!
        assertNull(MdnsPacketCodec.findMatchingQuestion(otherHost, "vittify.local"))

        val aaaaOnly = MdnsPacketCodec.parseQuery(buildQueryPacket("vittify.local", qtype = 28))!!
        assertNull(MdnsPacketCodec.findMatchingQuestion(aaaaOnly, "vittify.local"))

        val anyType = MdnsPacketCodec.parseQuery(buildQueryPacket("vittify.local", qtype = 255))!!
        assertNotNull(MdnsPacketCodec.findMatchingQuestion(anyType, "vittify.local"))
    }

    @Test
    fun `rejects truncated or looping compression pointer packets safely`() {
        assertNull(MdnsPacketCodec.parseQuery(byteArrayOf(1, 2, 3)))

        // Header claiming QDCOUNT=1 with pointer at offset 12 pointing to offset 12 (self-loop)
        val loop = byteArrayOf(
            0x00, 0x01, 0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
            0xC0.toByte(), 0x0C, 0x00, 0x01, 0x00, 0x01,
        )
        assertNull(MdnsPacketCodec.parseQuery(loop))
    }

    @Test
    fun `builds valid A record mDNS response with expected IPv4 and TTL`() {
        val ip = InetAddress.getByName("192.168.1.42") as Inet4Address
        val response = MdnsPacketCodec.buildARecordResponse("vittify.local", ip, ttlSeconds = 120)

        // Header QR=1, AA=1 -> 0x84 0x00, ANCOUNT=1
        assertEquals(0x84.toByte(), response[2])
        assertEquals(0x00.toByte(), response[3])
        assertEquals(0x00.toByte(), response[6])
        assertEquals(0x01.toByte(), response[7])

        // Last 4 bytes are the IPv4 address
        val tail = response.copyOfRange(response.size - 4, response.size)
        assertArrayEquals(byteArrayOf(192.toByte(), 168.toByte(), 1, 42), tail)

        // Ensure response is recognized as non-query
        val parsed = MdnsPacketCodec.parseQuery(response)
        assertNotNull(parsed)
        assertFalse(parsed!!.isQuery)
    }
}
