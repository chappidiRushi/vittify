package com.reddy.vittify.webcompanion.network

import android.content.Context
import com.reddy.vittify.webcompanion.contract.BulkUpdateTransactionsRequest
import com.reddy.vittify.webcompanion.contract.CreateCategoryRequest
import com.reddy.vittify.webcompanion.contract.DeleteAccountRequest
import com.reddy.vittify.webcompanion.contract.DeleteIdRequest
import com.reddy.vittify.webcompanion.contract.EmptyRequest
import com.reddy.vittify.webcompanion.contract.GlobalSearchRequest
import com.reddy.vittify.webcompanion.contract.ListTransactionsRequest
import com.reddy.vittify.webcompanion.contract.ParseNlpRequest
import com.reddy.vittify.webcompanion.contract.SaveShortcutsRequest
import com.reddy.vittify.webcompanion.contract.TransactionIdsRequest
import com.reddy.vittify.webcompanion.contract.UpsertAccountRequest
import com.reddy.vittify.webcompanion.contract.UpsertBudgetRequest
import com.reddy.vittify.webcompanion.contract.UpsertCardRequest
import com.reddy.vittify.webcompanion.contract.UpsertSubscriptionRequest
import com.reddy.vittify.webcompanion.contract.UpsertTransactionRequest
import com.reddy.vittify.webcompanion.contract.WebCompanionGateway
import com.reddy.vittify.webcompanion.contract.WebCompanionPreferencesDto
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
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.serialization.encodeToString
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
                    call.respondAuthResult(sessionManager.verifyChallenge(req, remoteIp))
                }

                post("/api/v1/auth/qr/init") {
                    onActivity()
                    val req = runCatching { call.receive<QrAuthInitRequest>() }.getOrNull()
                        ?: return@post call.respond(
                            HttpStatusCode.BadRequest,
                            ApiErrorResponse("BAD_REQUEST", "Invalid QR init payload."),
                        )
                    val remoteIp = call.request.origin.remoteAddress.removePrefix("::ffff:")
                    val initRes = runCatching {
                        sessionManager.createQrChallenge(req, remoteIp)
                    }.getOrElse { err ->
                        android.util.Log.e("KtorCompanionServer", "QR auth init failed", err)
                        return@post call.respond(
                            HttpStatusCode.BadRequest,
                            ApiErrorResponse("INVALID_KEY", "Could not initialize QR pairing."),
                        )
                    }
                    call.respond(initRes)
                }

                get("/api/v1/auth/qr/status") {
                    onActivity()
                    val qrId = call.request.queryParameters["qrId"]?.trim()
                    if (qrId.isNullOrEmpty()) {
                        return@get call.respond(
                            HttpStatusCode.BadRequest,
                            ApiErrorResponse("BAD_REQUEST", "Missing qrId query parameter."),
                        )
                    }
                    val remoteIp = call.request.origin.remoteAddress.removePrefix("::ffff:")
                    call.respond(sessionManager.getQrStatus(qrId, remoteIp))
                }

                post("/api/v1/auth/qr/claim") {
                    onActivity()
                    val req = runCatching { call.receive<QrAuthClaimRequest>() }.getOrNull()
                        ?: return@post call.respond(
                            HttpStatusCode.BadRequest,
                            ApiErrorResponse("BAD_REQUEST", "Invalid QR claim payload."),
                        )
                    val remoteIp = call.request.origin.remoteAddress.removePrefix("::ffff:")
                    call.respondAuthResult(sessionManager.claimQrChallenge(req, remoteIp))
                }

                // Session, Search & Settings
                postEncrypted<EmptyRequest, _>("/api/v1/session/overview", onActivity = onActivity) {
                    gateway.getOverview()
                }
                postEncrypted<GlobalSearchRequest, _>("/api/v1/search/global", onActivity = onActivity) { req ->
                    gateway.globalSearch(req.query)
                }
                postEncrypted<EmptyRequest, _>("/api/v1/settings/get", onActivity = onActivity) {
                    gateway.getBootstrapSettings()
                }
                postEncrypted<WebCompanionPreferencesDto, _>(
                    "/api/v1/settings/save",
                    onActivity = onActivity,
                    changedDomain = "settings",
                ) { prefs ->
                    gateway.saveWebPreferences(prefs)
                }

                // Accounts CRUD
                postEncrypted<EmptyRequest, _>("/api/v1/accounts/list", onActivity = onActivity) {
                    gateway.listAccounts()
                }
                postEncrypted<UpsertAccountRequest, _>(
                    "/api/v1/accounts/upsert",
                    onActivity = onActivity,
                    changedDomain = "accounts",
                ) { req ->
                    gateway.upsertAccount(req)
                }
                postEncrypted<DeleteAccountRequest, _>(
                    "/api/v1/accounts/delete",
                    onActivity = onActivity,
                    changedDomain = "accounts",
                ) { req ->
                    gateway.deleteAccount(req.id)
                }

                // Cards CRUD
                postEncrypted<EmptyRequest, _>("/api/v1/cards/list", onActivity = onActivity) {
                    gateway.listCards()
                }
                postEncrypted<UpsertCardRequest, _>(
                    "/api/v1/cards/upsert",
                    onActivity = onActivity,
                    changedDomain = "cards",
                ) { req ->
                    gateway.upsertCard(req)
                }
                postEncrypted<DeleteIdRequest, _>(
                    "/api/v1/cards/delete",
                    onActivity = onActivity,
                    changedDomain = "cards",
                ) { req ->
                    gateway.deleteCard(req.id)
                }

                // Transactions CRUD, Bulk Ops & NLP Quick Add
                postEncrypted<ListTransactionsRequest, _>("/api/v1/transactions/list", onActivity = onActivity) { req ->
                    gateway.listTransactions(req)
                }
                postEncrypted<UpsertTransactionRequest, _>(
                    "/api/v1/transactions/upsert",
                    onActivity = onActivity,
                    changedDomain = "transactions",
                ) { req ->
                    gateway.upsertTransaction(req)
                }
                postEncrypted<BulkUpdateTransactionsRequest, _>(
                    "/api/v1/transactions/bulk-update",
                    onActivity = onActivity,
                    changedDomain = "transactions",
                ) { req ->
                    gateway.bulkUpdateTransactions(req)
                }
                postEncrypted<TransactionIdsRequest, _>(
                    "/api/v1/transactions/bulk-delete",
                    onActivity = onActivity,
                    changedDomain = "transactions",
                ) { req ->
                    gateway.bulkDeleteTransactions(req.ids)
                }
                postEncrypted<TransactionIdsRequest, _>(
                    "/api/v1/transactions/restore",
                    onActivity = onActivity,
                    changedDomain = "transactions",
                ) { req ->
                    gateway.restoreTransactions(req.ids)
                }
                postEncrypted<ParseNlpRequest, _>("/api/v1/transactions/parse-nlp", onActivity = onActivity) { req ->
                    gateway.parseNlpDraft(req.input)
                }

                // Categories
                postEncrypted<EmptyRequest, _>("/api/v1/categories/list", onActivity = onActivity) {
                    gateway.listCategories()
                }
                postEncrypted<CreateCategoryRequest, _>(
                    "/api/v1/categories/create",
                    onActivity = onActivity,
                    changedDomain = "categories",
                ) { req ->
                    gateway.createCategory(req)
                }
                postEncrypted<DeleteIdRequest, _>(
                    "/api/v1/categories/delete",
                    onActivity = onActivity,
                    changedDomain = "categories",
                ) { req ->
                    gateway.deleteCategory(req.id)
                }

                // Budgets & Subscriptions
                postEncrypted<EmptyRequest, _>("/api/v1/budgets/list", onActivity = onActivity) {
                    gateway.listBudgets()
                }
                postEncrypted<UpsertBudgetRequest, _>(
                    "/api/v1/budgets/upsert",
                    onActivity = onActivity,
                    changedDomain = "budgets",
                ) { req ->
                    gateway.upsertBudget(req)
                }
                postEncrypted<DeleteIdRequest, _>(
                    "/api/v1/budgets/delete",
                    onActivity = onActivity,
                    changedDomain = "budgets",
                ) { req ->
                    gateway.deleteBudget(req.id)
                }

                postEncrypted<EmptyRequest, _>("/api/v1/subscriptions/list", onActivity = onActivity) {
                    gateway.listSubscriptions()
                }
                postEncrypted<UpsertSubscriptionRequest, _>(
                    "/api/v1/subscriptions/upsert",
                    onActivity = onActivity,
                    changedDomain = "subscriptions",
                ) { req ->
                    gateway.upsertSubscription(req)
                }
                postEncrypted<DeleteIdRequest, _>(
                    "/api/v1/subscriptions/delete",
                    onActivity = onActivity,
                    changedDomain = "subscriptions",
                ) { req ->
                    gateway.deleteSubscription(req.id)
                }

                // Shortcuts
                postEncrypted<EmptyRequest, _>("/api/v1/shortcuts/list", onActivity = onActivity) {
                    gateway.listShortcuts()
                }
                postEncrypted<SaveShortcutsRequest, _>(
                    "/api/v1/shortcuts/save",
                    onActivity = onActivity,
                    changedDomain = "shortcuts",
                ) { req ->
                    gateway.saveShortcuts(req.items)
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

    private suspend fun io.ktor.server.application.ApplicationCall.respondAuthResult(result: AuthResult) {
        when (result) {
            is AuthResult.Success -> respond(result.response)
            is AuthResult.RateLimited -> respond(
                HttpStatusCode.TooManyRequests,
                ApiErrorResponse(
                    "RATE_LIMITED",
                    "Too many attempts. Try again in ${result.retryAfterSeconds}s.",
                ),
            )
            is AuthResult.Rejected -> respond(
                HttpStatusCode.Unauthorized,
                ApiErrorResponse("AUTH_FAILED", result.reason),
            )
        }
    }

    private inline fun <reified Req, reified Res> Route.postEncrypted(
        path: String,
        noinline onActivity: () -> Unit,
        changedDomain: String? = null,
        noinline handler: suspend (Req) -> Res,
    ) {
        post(path) {
            onActivity()
            val envelope = runCatching { call.receive<EncryptedEnvelope>() }.getOrNull()
                ?: return@post call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse("BAD_ENVELOPE", "Invalid encrypted envelope."),
                )
            val plaintext = sessionManager.decryptClientEnvelope(envelope)
                ?: return@post call.respond(
                    HttpStatusCode.Unauthorized,
                    ApiErrorResponse("SESSION_INVALID", "Session expired or invalid."),
                )

            val requestObj = runCatching {
                json.decodeFromString<Req>(plaintext.ifBlank { "{}" })
            }.getOrNull()
                ?: return@post call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse("BAD_PAYLOAD", "Could not parse request payload."),
                )

            val result = try {
                handler(requestObj)
            } catch (e: IllegalArgumentException) {
                return@post call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse("VALIDATION_ERROR", e.message ?: "Invalid input."),
                )
            } catch (e: IllegalStateException) {
                return@post call.respond(
                    HttpStatusCode.Conflict,
                    ApiErrorResponse("CONFLICT", e.message ?: "Operation could not be completed."),
                )
            } catch (e: Exception) {
                android.util.Log.e("KtorCompanionServer", "Endpoint $path failed", e)
                return@post call.respond(
                    HttpStatusCode.InternalServerError,
                    ApiErrorResponse("SERVER_ERROR", "Phone could not complete that request."),
                )
            }

            val responseJson = json.encodeToString(result)
            val encryptedResponse = sessionManager.encryptServerPayload(envelope.sid, responseJson)
                ?: return@post call.respond(
                    HttpStatusCode.Unauthorized,
                    ApiErrorResponse("SESSION_INVALID", "Session expired."),
                )
            call.respond(encryptedResponse)

            if (changedDomain != null) {
                broadcastEvent(
                    type = "DATA_CHANGED",
                    dataJson = changedDomain,
                    excludeSessionId = envelope.sid,
                )
            }
        }
    }

    suspend fun broadcastEvent(
        type: String,
        dataJson: String? = null,
        excludeSessionId: String? = null,
    ) {
        if (activeSockets.isEmpty()) return
        val payload = json.encodeToString(
            WsFramePayload(
                type = type,
                timestampEpochMs = System.currentTimeMillis(),
                dataJson = dataJson,
            ),
        )
        for ((sid, socket) in activeSockets.entries) {
            if (sid == excludeSessionId) continue
            val env = sessionManager.encryptServerPayload(sid, payload) ?: continue
            runCatching {
                socket.send(Frame.Text(json.encodeToString(env)))
            }.onFailure {
                activeSockets.remove(sid)
            }
        }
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
        "ttf" -> ContentType("font", "ttf")
        "ico" -> ContentType("image", "x-icon")
        else -> ContentType.Application.OctetStream
    }
}
