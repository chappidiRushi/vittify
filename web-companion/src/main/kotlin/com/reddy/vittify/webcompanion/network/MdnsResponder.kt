package com.reddy.vittify.webcompanion.network

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure RFC 6762 DNS/mDNS wire-format parser and A-record response builder.
 */
object MdnsPacketCodec {
    const val MDNS_GROUP_ADDRESS = "224.0.0.251"
    const val MDNS_GROUP_ADDRESS_V6 = "ff02::fb"
    const val MDNS_PORT = 5353
    const val DEFAULT_HOSTNAME = "vittify.local"
    const val DEFAULT_TTL_SECONDS = 120

    private const val TYPE_A = 1
    private const val TYPE_ANY = 255
    private const val CLASS_IN = 1
    private const val CLASS_UNICAST_BIT = 0x8000
    private const val CLASS_CACHE_FLUSH_BIT = 0x8000

    data class MdnsQuestion(
        val qname: String,
        val qtype: Int,
        val qclass: Int,
        val unicastRequested: Boolean,
    )

    data class ParsedQuery(
        val transactionId: Int,
        val isQuery: Boolean,
        val questions: List<MdnsQuestion>,
    )

    fun normalizeHostname(raw: String): String =
        raw.trim().trimEnd('.').lowercase()

    fun parseQuery(packetBytes: ByteArray, length: Int = packetBytes.size): ParsedQuery? {
        if (length < 12 || length > packetBytes.size) return null

        val transactionId = readUInt16(packetBytes, 0)
        val flags = readUInt16(packetBytes, 2)
        val isQuery = (flags and 0x8000) == 0
        if (!isQuery) return ParsedQuery(transactionId, isQuery = false, questions = emptyList())

        val qdCount = readUInt16(packetBytes, 4)
        if (qdCount <= 0 || qdCount > 64) return null

        val questions = ArrayList<MdnsQuestion>(qdCount)
        var offset = 12
        for (i in 0 until qdCount) {
            val (name, nextOffset) = readDnsName(packetBytes, offset, length) ?: return null
            if (nextOffset + 4 > length) return null
            val qtype = readUInt16(packetBytes, nextOffset)
            val rawQclass = readUInt16(packetBytes, nextOffset + 2)
            offset = nextOffset + 4
            questions.add(
                MdnsQuestion(
                    qname = normalizeHostname(name),
                    qtype = qtype,
                    qclass = rawQclass and 0x7FFF,
                    unicastRequested = (rawQclass and CLASS_UNICAST_BIT) != 0,
                ),
            )
        }
        return ParsedQuery(transactionId = transactionId, isQuery = true, questions = questions)
    }

    fun findMatchingQuestion(
        query: ParsedQuery,
        targetHostname: String,
    ): MdnsQuestion? {
        if (!query.isQuery) return null
        val target = normalizeHostname(targetHostname)
        return query.questions.firstOrNull { q ->
            q.qname == target &&
                (q.qtype == TYPE_A || q.qtype == TYPE_ANY) &&
                (q.qclass == CLASS_IN || q.qclass == TYPE_ANY)
        }
    }

    /**
     * Builds an RFC 6762 mDNS response containing a single A record for [hostname].
     * For legacy unicast queries ([legacyTransactionId] != 0 and [echoQuestion] != null),
     * echoes the transaction ID and question per RFC 6762 §6.7.
     */
    fun buildARecordResponse(
        hostname: String,
        ipv4Address: Inet4Address,
        ttlSeconds: Int = DEFAULT_TTL_SECONDS,
        legacyTransactionId: Int = 0,
        echoQuestion: MdnsQuestion? = null,
    ): ByteArray {
        val canonicalHost = normalizeHostname(hostname)
        val out = ByteArrayOutputStream(128)

        val includeQuestion = echoQuestion != null
        val qdCount = if (includeQuestion) 1 else 0

        // Header (12 bytes)
        writeUInt16(out, legacyTransactionId)
        writeUInt16(out, 0x8400) // QR=1 (Response), AA=1 (Authoritative)
        writeUInt16(out, qdCount)
        writeUInt16(out, 1) // ANCOUNT = 1
        writeUInt16(out, 0) // NSCOUNT = 0
        writeUInt16(out, 0) // ARCOUNT = 0

        if (echoQuestion != null) {
            writeDnsName(out, echoQuestion.qname)
            writeUInt16(out, echoQuestion.qtype)
            writeUInt16(out, echoQuestion.qclass)
        }

        // Answer RR: <hostname> IN (cache-flush) A <ttl> <4-byte IPv4>
        writeDnsName(out, canonicalHost)
        writeUInt16(out, TYPE_A)
        val rclass = if (includeQuestion) CLASS_IN else (CLASS_IN or CLASS_CACHE_FLUSH_BIT)
        writeUInt16(out, rclass)
        writeUInt32(out, ttlSeconds.coerceAtLeast(0).toLong())
        writeUInt16(out, 4) // RDLENGTH
        out.write(ipv4Address.address)

        return out.toByteArray()
    }

    private fun readDnsName(buf: ByteArray, startOffset: Int, limit: Int): Pair<String, Int>? {
        val labels = ArrayList<String>()
        var offset = startOffset
        var jumped = false
        var endOffset = startOffset
        var jumps = 0

        while (true) {
            if (offset >= limit) return null
            val len = buf[offset].toInt() and 0xFF
            if (len == 0) {
                if (!jumped) endOffset = offset + 1
                break
            }
            if ((len and 0xC0) == 0xC0) {
                if (offset + 1 >= limit) return null
                val ptr = ((len and 0x3F) shl 8) or (buf[offset + 1].toInt() and 0xFF)
                if (ptr >= limit || ptr < 12) return null
                if (!jumped) endOffset = offset + 2
                jumped = true
                offset = ptr
                jumps++
                if (jumps > 16) return null
            } else if ((len and 0xC0) != 0) {
                return null
            } else {
                offset++
                if (offset + len > limit) return null
                labels.add(String(buf, offset, len, StandardCharsets.UTF_8))
                offset += len
            }
        }
        return labels.joinToString(".") to endOffset
    }

    private fun writeDnsName(out: ByteArrayOutputStream, hostname: String) {
        val clean = hostname.trim().trimEnd('.')
        if (clean.isNotEmpty()) {
            for (label in clean.split('.')) {
                val bytes = label.toByteArray(StandardCharsets.UTF_8)
                val capped = bytes.size.coerceAtMost(63)
                out.write(capped)
                out.write(bytes, 0, capped)
            }
        }
        out.write(0)
    }

    private fun readUInt16(buf: ByteArray, offset: Int): Int =
        ((buf[offset].toInt() and 0xFF) shl 8) or (buf[offset + 1].toInt() and 0xFF)

    private fun writeUInt16(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun writeUInt32(out: ByteArrayOutputStream, value: Long) {
        out.write(((value ushr 24) and 0xFF).toInt())
        out.write(((value ushr 16) and 0xFF).toInt())
        out.write(((value ushr 8) and 0xFF).toInt())
        out.write((value and 0xFF).toInt())
    }
}

/**
 * Lightweight RFC 6762 mDNS responder advertising `vittify.local` on the active Wi-Fi interface
 * so users can connect at `http://vittify.local:<port>` without memorizing a DHCP IP address.
 */
@Singleton
class MdnsResponder @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    companion object {
        private const val TAG = "MdnsResponder"
    }

    private val running = AtomicBoolean(false)
    private var socket: MulticastSocket? = null
    private var workerThread: Thread? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var activeHostname: String = MdnsPacketCodec.DEFAULT_HOSTNAME
    private var activeLanInfo: LanInterfaceInfo? = null
    private var activeGroupV4: InetSocketAddress? = null
    private var activeGroupV6: InetSocketAddress? = null
    private var activeNetIf: NetworkInterface? = null

    /**
     * Starts advertising [hostname] for [lanInfo]. Returns true if the mDNS socket bound cleanly;
     * returns false on failure without failing the HTTP server startup.
     */
    @Synchronized
    fun start(
        lanInfo: LanInterfaceInfo,
        hostname: String = MdnsPacketCodec.DEFAULT_HOSTNAME,
    ): Boolean {
        stop()

        val normalizedHost = MdnsPacketCodec.normalizeHostname(hostname)
        val result = runCatching {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val lock = wifiManager?.createMulticastLock("vittify_web_companion_mdns")?.apply {
                setReferenceCounted(false)
                acquire()
            }
            multicastLock = lock

            val netIf = NetworkInterface.getByInetAddress(lanInfo.ipv4Address)
            val groupAddrV4 = InetAddress.getByName(MdnsPacketCodec.MDNS_GROUP_ADDRESS)
            val groupSocketAddrV4 = InetSocketAddress(groupAddrV4, MdnsPacketCodec.MDNS_PORT)

            val groupAddrV6 = runCatching {
                val raw = InetAddress.getByName(MdnsPacketCodec.MDNS_GROUP_ADDRESS_V6) as? Inet6Address
                if (raw != null && netIf != null) {
                    Inet6Address.getByAddress(null, raw.address, netIf)
                } else {
                    raw
                }
            }.getOrNull()
            val groupSocketAddrV6 = groupAddrV6?.let { InetSocketAddress(it, MdnsPacketCodec.MDNS_PORT) }

            val ms = MulticastSocket(null).apply {
                reuseAddress = true
                soTimeout = 1_000
                timeToLive = 255
                bind(InetSocketAddress(MdnsPacketCodec.MDNS_PORT))
                if (netIf != null) {
                    networkInterface = netIf
                    joinGroup(groupSocketAddrV4, netIf)
                    if (groupSocketAddrV6 != null) {
                        runCatching { joinGroup(groupSocketAddrV6, netIf) }
                    }
                } else {
                    joinGroup(groupAddrV4)
                    if (groupAddrV6 != null) {
                        runCatching { joinGroup(groupAddrV6) }
                    }
                }
            }

            socket = ms
            activeHostname = normalizedHost
            activeLanInfo = lanInfo
            activeGroupV4 = groupSocketAddrV4
            activeGroupV6 = groupSocketAddrV6
            activeNetIf = netIf
            running.set(true)

            val thread = Thread(
                { runLoop(ms, groupAddrV4, groupAddrV6, normalizedHost, lanInfo) },
                "VittifyMdnsResponder",
            ).apply {
                isDaemon = true
                start()
            }
            workerThread = thread
            true
        }

        return result.getOrElse { err ->
            Log.w(TAG, "Could not start mDNS responder for $normalizedHost: ${err.message}")
            stop()
            false
        }
    }

    private fun runLoop(
        ms: MulticastSocket,
        groupAddrV4: InetAddress,
        groupAddrV6: Inet6Address?,
        hostname: String,
        lanInfo: LanInterfaceInfo,
    ) {
        // Send brief initial announcements on both IPv4 (224.0.0.251) and IPv6 (ff02::fb).
        val announcement = MdnsPacketCodec.buildARecordResponse(
            hostname = hostname,
            ipv4Address = lanInfo.ipv4Address,
        )
        repeat(2) { idx ->
            if (!running.get()) return
            sendMulticast(ms, groupAddrV4, groupAddrV6, announcement)
            if (idx == 0) {
                runCatching { Thread.sleep(250L) }
            }
        }

        val buffer = ByteArray(1500)
        val packet = DatagramPacket(buffer, buffer.size)

        while (running.get()) {
            try {
                packet.length = buffer.size
                ms.receive(packet)
                val query = MdnsPacketCodec.parseQuery(packet.data, packet.length) ?: continue
                val match = MdnsPacketCodec.findMatchingQuestion(query, hostname) ?: continue

                val isLegacyUnicast = packet.port != MdnsPacketCodec.MDNS_PORT
                val replyBytes = if (isLegacyUnicast) {
                    MdnsPacketCodec.buildARecordResponse(
                        hostname = hostname,
                        ipv4Address = lanInfo.ipv4Address,
                        ttlSeconds = 10,
                        legacyTransactionId = query.transactionId,
                        echoQuestion = match,
                    )
                } else {
                    MdnsPacketCodec.buildARecordResponse(
                        hostname = hostname,
                        ipv4Address = lanInfo.ipv4Address,
                    )
                }

                if (isLegacyUnicast || match.unicastRequested) {
                    val replyPacket = DatagramPacket(replyBytes, replyBytes.size, packet.address, packet.port)
                    runCatching { ms.send(replyPacket) }
                } else {
                    sendMulticast(ms, groupAddrV4, groupAddrV6, replyBytes)
                }
            } catch (_: SocketTimeoutException) {
                // Normal poll timeout so stop() exits promptly
            } catch (_: Exception) {
                if (!running.get()) break
            }
        }
    }

    private fun sendMulticast(
        ms: MulticastSocket,
        groupAddrV4: InetAddress,
        groupAddrV6: Inet6Address?,
        bytes: ByteArray,
    ) {
        val packetV4 = DatagramPacket(bytes, bytes.size, groupAddrV4, MdnsPacketCodec.MDNS_PORT)
        runCatching { ms.send(packetV4) }
        if (groupAddrV6 != null) {
            val packetV6 = DatagramPacket(bytes, bytes.size, groupAddrV6, MdnsPacketCodec.MDNS_PORT)
            runCatching { ms.send(packetV6) }
        }
    }

    @Synchronized
    fun stop() {
        val wasRunning = running.getAndSet(false)
        val ms = socket
        val lan = activeLanInfo
        val grpV4 = activeGroupV4
        val grpV6 = activeGroupV6
        if (wasRunning && ms != null && lan != null) {
            runCatching {
                val goodbye = MdnsPacketCodec.buildARecordResponse(
                    hostname = activeHostname,
                    ipv4Address = lan.ipv4Address,
                    ttlSeconds = 0,
                )
                val v4 = grpV4?.address ?: InetAddress.getByName(MdnsPacketCodec.MDNS_GROUP_ADDRESS)
                val v6 = grpV6?.address as? Inet6Address
                sendMulticast(ms, v4, v6, goodbye)
            }
        }

        if (ms != null) {
            val nif = activeNetIf
            if (grpV4 != null && nif != null) {
                runCatching { ms.leaveGroup(grpV4, nif) }
            }
            if (grpV6 != null && nif != null) {
                runCatching { ms.leaveGroup(grpV6, nif) }
            }
            runCatching { ms.close() }
        }
        socket = null
        activeLanInfo = null
        activeGroupV4 = null
        activeGroupV6 = null
        activeNetIf = null

        workerThread?.interrupt()
        workerThread = null

        runCatching {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        }
        multicastLock = null
    }
}
