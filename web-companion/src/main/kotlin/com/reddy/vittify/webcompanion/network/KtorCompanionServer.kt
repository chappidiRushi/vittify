package com.reddy.vittify.webcompanion.network

import android.content.Context
import com.reddy.vittify.webcompanion.contract.WebCompanionGateway
import com.reddy.vittify.webcompanion.session.AuthResult
import com.reddy.vittify.webcompanion.session.CompanionSessionManager
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.http.CacheControl
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.connector
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.netty.NettyApplicationEngine
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.origin
import io.ktor.server.request.path
import io.ktor.server.request.receive
import io.ktor.server.response.cacheControl
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.serialization.json.Json
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Embedded Ktor Netty HTTP + WebSocket server bound strictly to the local Wi-Fi IPv4 interface.
 * Serves the bundled React web application directly from Android assets (`assets/web/`)
 * and exchanges all sensitive session/financial payloads over AES-256-GCM envelopes.
 */
@Singleton
class KtorCompanionServer @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val networkGuard: LanNetworkGuard,
    private val sessionManager: CompanionSessionManager,
    private val gateway: WebCompanionGateway,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private var server: EmbeddedServer<NettyApplicationEngine, NettyApplicationEngine.Configuration>? = null
    private val activeSockets = ConcurrentHashMap<String, io.ktor.websocket.WebSocketSession>()

    @Synchronized
    fun start(
        lanInfo: LanInterfaceInfo,
        port: Int,
        onActivity: () -> Unit,
    ) {
        stop()

        val engine = embeddedServer(
            Netty,
            configure = {
                connector {
                    host = lanInfo.hostAddress
                    this.port = port
                }
            },
        ) {
            install(ContentNegotiation) {
                json(this@KtorCompanionServer.json)
            }

            install(WebSockets)

            // Keep dev-server CORS support for Vite local dev; production UI is same-origin.
            install(CORS) {
                allowHost("localhost:5173", schemes = listOf("http", "https"))
                allowHost("127.0.0.1:5173", schemes = listOf("http", "https"))
                allowMethod(HttpMethod.Options)
                allowMethod(HttpMethod.Get)
                allowMethod(HttpMethod.Post)
                allowMethod(HttpMethod.Put)
                allowMethod(HttpMethod.Delete)
                allowHeader(HttpHeaders.ContentType)
                allowHeader(HttpHeaders.Authorization)
                allowHeader("X-Vittify-Session")
            }

            intercept(ApplicationCallPipeline.Plugins) {
                val remoteIp = call.request.origin.remoteAddress
                if (!networkGuard.isAllowedLanClient(remoteIp, lanInfo)) {
                    call.respond(
                        HttpStatusCode.Forbidden,
                        ApiErrorResponse("NON_LAN_CLIENT", "Connections are restricted to local Wi-Fi."),
                    )
                    finish()
                }
            }

            routing {
                get("/api/v1/health") {
                    onActivity()
                    call.respond(
                        HealthResponse(
                            deviceName = gateway.getDeviceDisplayName(),
                        ),
                    )
                }

                post("/api/v1/auth/challenge") {
                    onActivity()
                    val req = runCatching { call.receive<AuthChallengeRequest>() }.getOrNull()
                        ?: return@post call.respond(
                            HttpStatusCode.BadRequest,
                            ApiErrorResponse("BAD_REQUEST", "Invalid challenge payload."),
                        )
                    val remoteIp = call.request.origin.remoteAddress.removePrefix("::ffff:")
                    val challenge = runCatching {
                        sessionManager.createChallenge(req, remoteIp)
                    }.getOrElse { err ->
                        android.util.Log.e("KtorCompanionServer", "Auth challenge failed", err)
                        return@post call.respond(
                            HttpStatusCode.BadRequest,
                            ApiErrorResponse("INVALID_KEY", "Could not initialize secure handshake."),
                        )
                    }
                    call.respond(challenge)
                }

                post("/api/v1/auth/verify") {
                    onActivity()
                    val req = runCatching { call.receive<AuthVerifyRequest>() }.getOrNull()
                        ?: return@post call.respond(
                            HttpStatusCode.BadRequest,
                            ApiErrorResponse("BAD_REQUEST", "Invalid verify payload."),
                        )
                    val remoteIp = call.request.origin.remoteAddress.removePrefix("::ffff:")
                    when (val result = sessionManager.verifyChallenge(req, remoteIp)) {
                        is AuthResult.Success -> call.respond(result.response)
                        is AuthResult.RateLimited -> call.respond(
                            HttpStatusCode.TooManyRequests,
                            ApiErrorResponse(
                                "RATE_LIMITED",
                                "Too many attempts. Try again in ${result.retryAfterSeconds}s.",
                            ),
                        )
                        is AuthResult.Rejected -> call.respond(
                            HttpStatusCode.Unauthorized,
                            ApiErrorResponse("AUTH_FAILED", result.reason),
                        )
                    }
                }

                post("/api/v1/session/overview") {
                    onActivity()
                    val envelope = runCatching { call.receive<EncryptedEnvelope>() }.getOrNull()
                        ?: return@post call.respond(
                            HttpStatusCode.BadRequest,
                            ApiErrorResponse("BAD_ENVELOPE", "Invalid encrypted envelope."),
                        )
                    sessionManager.decryptClientEnvelope(envelope)
                        ?: return@post call.respond(
                            HttpStatusCode.Unauthorized,
                            ApiErrorResponse("SESSION_INVALID", "Session expired or invalid."),
                        )

                    val overviewJson = json.encodeToString(gateway.getOverview())
                    val encryptedResponse = sessionManager.encryptServerPayload(envelope.sid, overviewJson)
                        ?: return@post call.respond(
                            HttpStatusCode.Unauthorized,
                            ApiErrorResponse("SESSION_INVALID", "Session expired."),
                        )
                    call.respond(encryptedResponse)
                }

                post("/api/v1/auth/logout") {
                    val envelope = runCatching { call.receive<EncryptedEnvelope>() }.getOrNull()
                    if (envelope != null && sessionManager.decryptClientEnvelope(envelope) != null) {
                        revokeAndCloseSocket(envelope.sid)
                        call.respond(HttpStatusCode.OK, mapOf("status" to "logged_out"))
                    } else {
                        call.respond(
                            HttpStatusCode.Unauthorized,
                            ApiErrorResponse("SESSION_INVALID", "Invalid session."),
                        )
                    }
                }

                webSocket("/api/v1/ws") {
                    val sid = call.request.queryParameters["sid"]
                    if (sid.isNullOrBlank() || !sessionManager.validateSession(sid)) {
                        close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Unauthorized"))
                        return@webSocket
                    }

                    activeSockets[sid] = this
                    onActivity()

                    try {
                        val helloPayload = json.encodeToString(
                            WsFramePayload(
                                type = "CONNECTED",
                                timestampEpochMs = System.currentTimeMillis(),
                            ),
                        )
                        sessionManager.encryptServerPayload(sid, helloPayload)?.let { env ->
                            send(Frame.Text(json.encodeToString(env)))
                        }

                        for (frame in incoming) {
                            if (frame !is Frame.Text) continue
                            onActivity()
                            val env = runCatching {
                                json.decodeFromString<EncryptedEnvelope>(frame.readText())
                            }.getOrNull() ?: continue

                            if (env.sid != sid) continue
                            val plaintext = sessionManager.decryptClientEnvelope(env) ?: continue
                            val msg = runCatching {
                                json.decodeFromString<WsFramePayload>(plaintext)
                            }.getOrNull() ?: continue

                            if (msg.type == "PING") {
                                val pong = json.encodeToString(
                                    WsFramePayload(
                                        type = "PONG",
                                        timestampEpochMs = System.currentTimeMillis(),
                                    ),
                                )
                                sessionManager.encryptServerPayload(sid, pong)?.let { replyEnv ->
                                    send(Frame.Text(json.encodeToString(replyEnv)))
                                }
                            }
                        }
                    } finally {
                        activeSockets.remove(sid)
                    }
                }

                // Serve bundled Vite React SPA from assets/web/
                get("{...}") {
                    val requestPath = call.request.path().trimStart('/')
                    if (requestPath.startsWith("api/")) {
                        return@get call.respond(
                            HttpStatusCode.NotFound,
                            ApiErrorResponse("NOT_FOUND", "Endpoint not found."),
                        )
                    }

                    val safePath = sanitizeAssetPath(requestPath)
                    val assetPath = if (safePath.isNullOrEmpty()) "web/index.html" else "web/$safePath"
                    val bytes = readAssetBytes(assetPath)
                    if (bytes != null) {
                        val contentType = contentTypeFor(assetPath)
                        if (assetPath.startsWith("web/assets/")) {
                            call.response.cacheControl(CacheControl.MaxAge(maxAgeSeconds = 31_536_000))
                        } else {
                            call.response.cacheControl(CacheControl.NoCache(null))
                        }
                        call.respondBytes(bytes, contentType)
                        return@get
                    }

                    // SPA fallback for client routes (avoid falling back for missing asset files)
                    if (!safePath.isNullOrEmpty() && safePath.substringAfterLast('/').contains('.')) {
                        return@get call.respond(HttpStatusCode.NotFound)
                    }

                    val indexBytes = readAssetBytes("web/index.html")
                    if (indexBytes != null) {
                        call.response.cacheControl(CacheControl.NoCache(null))
                        call.respondBytes(indexBytes, ContentType.Text.Html)
                    } else {
                        call.respond(
                            HttpStatusCode.ServiceUnavailable,
                            ApiErrorResponse("WEB_UI_MISSING", "Web companion UI assets are not bundled."),
                        )
                    }
                }
            }
        }

        engine.start(wait = false)
        server = engine
    }

    suspend fun revokeAndCloseSocket(sessionId: String) {
        sessionManager.revokeSession(sessionId)
        val socket = activeSockets.remove(sessionId)
        runCatching {
            socket?.close(CloseReason(CloseReason.Codes.NORMAL, "Session revoked"))
        }
    }

    @Synchronized
    fun stop() {
        activeSockets.clear()
        runCatching { server?.stop(gracePeriodMillis = 250, timeoutMillis = 1_000) }
        server = null
    }

    private fun sanitizeAssetPath(rawPath: String): String? {
        if (rawPath.isBlank()) return ""
        val segments = rawPath.split('/').filter { it.isNotEmpty() }
        if (segments.any { it == "." || it == ".." || it.contains('\\') }) return null
        return segments.joinToString("/")
    }

    private fun readAssetBytes(assetPath: String): ByteArray? = try {
        context.assets.open(assetPath).use { it.readBytes() }
    } catch (_: IOException) {
        null
    }

    private fun contentTypeFor(path: String): ContentType = when (path.substringAfterLast('.', "").lowercase()) {
        "html" -> ContentType.Text.Html
        "js", "mjs" -> ContentType.Application.JavaScript
        "css" -> ContentType.Text.CSS
        "json" -> ContentType.Application.Json
        "svg" -> ContentType.Image.SVG
        "png" -> ContentType.Image.PNG
        "jpg", "jpeg" -> ContentType.Image.JPEG
        "webp" -> ContentType("image", "webp")
        "woff" -> ContentType("font", "woff")
        "woff2" -> ContentType("font", "woff2")
        "ico" -> ContentType("image", "x-icon")
        else -> ContentType.Application.OctetStream
    }
}
