package com.reddy.vittify.webcompanion.network

import com.reddy.vittify.webcompanion.contract.WebCompanionGateway
import com.reddy.vittify.webcompanion.crypto.SelfSignedCertGenerator
import com.reddy.vittify.webcompanion.session.AuthResult
import com.reddy.vittify.webcompanion.session.CompanionSessionManager
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.engine.sslConnector
import io.ktor.server.netty.Netty
import io.ktor.server.netty.NettyApplicationEngine
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.origin
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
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
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Embedded Ktor Netty TLS + WebSocket server bound strictly to the local Wi-Fi IPv4 interface.
 * Provides generic auth, encrypted envelope transport, and live session WebSocket channels.
 */
@Singleton
class KtorCompanionServer @Inject constructor(
    private val certGenerator: SelfSignedCertGenerator,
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

        val tls = certGenerator.generateForLanIp(lanInfo.ipv4Address)

        val engine = embeddedServer(
            Netty,
            configure = {
                sslConnector(
                    keyStore = tls.keyStore,
                    keyAlias = tls.alias,
                    keyStorePassword = { tls.password },
                    privateKeyPassword = { tls.password },
                ) {
                    host = lanInfo.hostAddress
                    this.port = port
                }
            },
        ) {
            install(ContentNegotiation) {
                json(this@KtorCompanionServer.json)
            }

            install(WebSockets)

            install(CORS) {
                allowHost("vittify.in", schemes = listOf("https"))
                allowHost("www.vittify.in", schemes = listOf("https"))
                allowHost("localhost:5173", schemes = listOf("http", "https"))
                allowHost("127.0.0.1:5173", schemes = listOf("http", "https"))
                allowHost("localhost:4173", schemes = listOf("http", "https"))
                allowMethod(HttpMethod.Options)
                allowMethod(HttpMethod.Get)
                allowMethod(HttpMethod.Post)
                allowMethod(HttpMethod.Put)
                allowMethod(HttpMethod.Delete)
                allowHeader(HttpHeaders.ContentType)
                allowHeader(HttpHeaders.Authorization)
                allowHeader("X-Vittify-Session")
                allowHeader("Access-Control-Request-Private-Network")
            }

            // Support Chromium Private Network Access (HTTPS origin -> private LAN IP)
            intercept(ApplicationCallPipeline.Plugins) {
                call.response.headers.append("Access-Control-Allow-Private-Network", "true")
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
                get("/trust") {
                    call.respondText(
                        """
                        <!doctype html>
                        <html lang="en">
                        <head><meta charset="utf-8"><title>Vittify Phone Trusted</title></head>
                        <body style="font-family:system-ui;background:#0b0b0f;color:#f4f4f8;display:grid;place-items:center;min-height:100vh;margin:0;padding:24px;">
                          <div style="max-width:440px;background:#12121a;padding:28px;border-radius:24px;">
                            <h1 style="margin:0 0 12px;font-size:20px;">Phone certificate trusted</h1>
                            <p style="margin:0;color:#b0b0c6;line-height:1.5;">You can close this tab and return to <strong>vittify.in/web</strong> to finish connecting.</p>
                          </div>
                        </body>
                        </html>
                        """.trimIndent(),
                        ContentType.Text.Html,
                    )
                }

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
}
