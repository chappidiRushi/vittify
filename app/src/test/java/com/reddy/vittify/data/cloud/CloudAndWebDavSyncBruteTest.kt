package com.reddy.vittify.data.cloud

import com.reddy.vittify.data.cloud.providers.WebDavStorageProvider
import com.reddy.vittify.data.cloud.security.BackupEncryptionEngine
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CloudAndWebDavSyncBruteTest {

    private lateinit var tempDir: File
    private val encryption = BackupEncryptionEngine()
    private val webDav = WebDavStorageProvider()
    private var serverSocket: ServerSocket? = null
    private val running = AtomicBoolean(false)

    @Before
    fun setUp() {
        tempDir = File.createTempFile("vittify_cloud_test", "").apply {
            delete()
            mkdirs()
        }
    }

    @After
    fun tearDown() {
        running.set(false)
        runCatching { serverSocket?.close() }
        tempDir.deleteRecursively()
    }

    @Test
    fun encryption_roundTripsLargeMultiChunkPayload() {
        val plain = File(tempDir, "large.zip")
        val payload = ByteArray(128 * 1024 + 37) { (it * 31).toByte() }
        plain.writeBytes(payload)

        val enc = File(tempDir, "large.enc")
        val dec = File(tempDir, "dec.zip")

        assertTrue(encryption.encryptFile(plain, enc, "S3cure-P@ssphrase!").isSuccess)
        assertTrue(encryption.isEncryptedBackup(enc))
        assertFalse(encryption.isEncryptedBackup(plain))
        assertFalse(payload.contentEquals(enc.readBytes()))

        assertTrue(encryption.decryptFile(enc, dec, "S3cure-P@ssphrase!").isSuccess)
        assertArrayEquals(payload, dec.readBytes())
    }

    @Test
    fun encryption_rejectsWrongPassphraseTamperingAndTruncatedHeader() {
        val plain = File(tempDir, "p.zip").apply { writeText("secret financial backup") }
        val enc = File(tempDir, "p.enc")
        val out = File(tempDir, "out.zip")

        assertTrue(encryption.encryptFile(plain, enc, "correct").isSuccess)
        assertTrue(encryption.decryptFile(enc, out, "wrong").isFailure)
        assertFalse("Failed decrypt must delete partial output", out.exists())

        val tamperedBytes = enc.readBytes()
        tamperedBytes[tamperedBytes.lastIndex] = (tamperedBytes.last().toInt() xor 0xFF).toByte()
        val tampered = File(tempDir, "tampered.enc").apply { writeBytes(tamperedBytes) }
        assertTrue(encryption.decryptFile(tampered, out, "correct").isFailure)
        assertFalse(out.exists())

        assertTrue(encryption.encryptFile(plain, enc, "").isFailure)
        assertTrue(encryption.decryptFile(enc, out, "").isFailure)

        val truncated = File(tempDir, "trunc.enc").apply { writeBytes("CSH_ENC1short".toByteArray()) }
        assertFalse(encryption.isEncryptedBackup(truncated))
        assertTrue(encryption.decryptFile(truncated, out, "correct").isFailure)
    }

    @Test
    fun webDav_fullRoundTrip_skipsBothCollectionFormsAndEnforcesMkcolError() = runBlocking {
        val storedFiles = ConcurrentHashMap<String, ByteArray>()
        val lastAuthHeader = AtomicReference<String?>(null)
        val mkcolStatus = AtomicInteger(201)
        val putCount = AtomicInteger(0)
        val dirExists = ConcurrentHashMap.newKeySet<String>()

        val ss = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        serverSocket = ss
        running.set(true)
        thread(isDaemon = true) {
            while (running.get()) {
                val socket = try {
                    ss.accept()
                } catch (_: Exception) {
                    break
                }
                thread(isDaemon = true) {
                    socket.use { s ->
                        val input = BufferedInputStream(s.getInputStream())
                        val requestLine = readAsciiLine(input) ?: return@use
                        val parts = requestLine.split(" ")
                        if (parts.size < 2) return@use
                        val method = parts[0]
                        val path = parts[1]
                        val headers = mutableMapOf<String, String>()
                        while (true) {
                            val line = readAsciiLine(input) ?: break
                            if (line.isEmpty()) break
                            val colon = line.indexOf(':')
                            if (colon > 0) {
                                headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
                            }
                        }
                        lastAuthHeader.set(headers["authorization"])
                        val contentLen = headers["content-length"]?.toIntOrNull() ?: 0
                        val reqBody = if (contentLen > 0) readExact(input, contentLen) else ByteArray(0)

                        val out = s.getOutputStream()
                        fun respond(status: Int, reason: String, body: ByteArray = ByteArray(0), contentType: String = "application/octet-stream") {
                            val resp = "HTTP/1.1 $status $reason\r\nContent-Type: $contentType\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                            out.write(resp.toByteArray(Charsets.US_ASCII))
                            if (body.isNotEmpty()) out.write(body)
                            out.flush()
                        }

                        when (method) {
                            "PROPFIND" -> {
                                val depth = headers["depth"] ?: "0"
                                if (path == "/dav" || path == "/dav/" || dirExists.contains(path.trimEnd('/'))) {
                                    val xml = if (depth == "1") {
                                        """
                                        <?xml version="1.0" encoding="utf-8"?>
                                        <d:multistatus xmlns:d="DAV:">
                                          <d:response>
                                            <d:href>$path</d:href>
                                            <d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat>
                                          </d:response>
                                          <d:response>
                                            <d:href>${path.trimEnd('/')}/subdir</d:href>
                                            <d:propstat><d:prop><d:resourcetype><d:collection></d:collection></d:resourcetype><d:displayname>subdir</d:displayname></d:prop></d:propstat>
                                          </d:response>
                                          ${
                                            storedFiles.entries.joinToString("\n") { (k, v) ->
                                                """
                                                <d:response>
                                                  <d:href>$k</d:href>
                                                  <d:propstat><d:prop>
                                                    <d:displayname>${k.substringAfterLast('/')}</d:displayname>
                                                    <d:getcontentlength>${v.size}</d:getcontentlength>
                                                    <d:getlastmodified>Mon, 28 Dec 2026 07:00:00 GMT</d:getlastmodified>
                                                    <d:resourcetype/>
                                                  </d:prop></d:propstat>
                                                </d:response>
                                                """.trimIndent()
                                            }
                                        }
                                        </d:multistatus>
                                        """.trimIndent()
                                    } else {
                                        "<d:multistatus xmlns:d=\"DAV:\"/>"
                                    }
                                    respond(207, "Multi-Status", xml.toByteArray(Charsets.UTF_8), "application/xml")
                                } else {
                                    respond(404, "Not Found")
                                }
                            }
                            "MKCOL" -> {
                                val code = mkcolStatus.get()
                                if (code in 200..299) dirExists.add(path.trimEnd('/'))
                                respond(code, if (code == 201) "Created" else "Forbidden")
                            }
                            "PUT" -> {
                                putCount.incrementAndGet()
                                storedFiles[path] = reqBody
                                respond(201, "Created")
                            }
                            "GET" -> {
                                val bytes = storedFiles[path]
                                if (bytes != null) respond(200, "OK", bytes) else respond(404, "Not Found")
                            }
                            "DELETE" -> {
                                val removed = storedFiles.remove(path) != null
                                respond(if (removed) 204 else 404, if (removed) "No Content" else "Not Found")
                            }
                            else -> respond(405, "Method Not Allowed")
                        }
                    }
                }
            }
        }

        val port = ss.localPort
        val cfg = CloudProviderConfig.WebDavConfig(
            url = "http://127.0.0.1:$port/dav",
            username = "alice",
            passwordOrToken = "pw",
            isEnabled = true
        )

        assertTrue(webDav.authenticate(cfg).isSuccess)
        assertTrue(lastAuthHeader.get()!!.startsWith("Basic "))

        val localFile = File(tempDir, "sync-a.enc").apply { writeText("hello-webdav") }

        mkcolStatus.set(403)
        assertTrue(webDav.uploadFile(localFile, "vittify_sync/sync-a.enc", cfg, null).isFailure)
        assertEquals(0, putCount.get())

        mkcolStatus.set(201)
        assertTrue(webDav.uploadFile(localFile, "vittify_sync/sync-a.enc", cfg, null).isSuccess)
        assertEquals(1, putCount.get())

        val listed = webDav.listFiles("vittify_sync", cfg)
        assertTrue(listed.isSuccess)
        assertEquals(1, listed.getOrThrow().size)
        assertEquals("sync-a.enc", listed.getOrThrow().single().name)

        val downloaded = File(tempDir, "down.enc")
        assertTrue(webDav.downloadFile("vittify_sync/sync-a.enc", downloaded, cfg, null).isSuccess)
        assertEquals("hello-webdav", downloaded.readText())

        assertTrue(webDav.deleteFile("vittify_sync/sync-a.enc", cfg).isSuccess)
        assertTrue(webDav.deleteFile("vittify_sync/sync-a.enc", cfg).isSuccess)
    }

    private fun readAsciiLine(input: BufferedInputStream): String? {
        val baos = ByteArrayOutputStream()
        var b = input.read()
        if (b == -1) return null
        while (b != -1 && b != '\n'.code) {
            if (b != '\r'.code) baos.write(b)
            b = input.read()
        }
        return baos.toString(Charsets.US_ASCII.name())
    }

    private fun readExact(input: BufferedInputStream, length: Int): ByteArray {
        val buf = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val read = input.read(buf, offset, length - offset)
            if (read == -1) break
            offset += read
        }
        return if (offset == length) buf else buf.copyOf(offset)
    }
}
