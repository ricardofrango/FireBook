package com.ricardofrango.firebook.logging

import com.ricardofrango.firebook.api.ApiHeaders
import com.ricardofrango.firebook.auth.routes.UserPrincipal
import io.ktor.server.application.*
import io.ktor.server.application.hooks.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.util.*
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import java.util.UUID

/**
 * Writes one log line for every request (REQUIREMENTS section 23.4), with these fields:
 *
 * - `requestId`: new for each request, also returned in the `X-Request-Id` response header;
 * - `appSessionId`: the app run, from the `X-Session-Id` request header. Logged only if it is a UUID;
 * - `sessionId` and `userId`: the sign-in session and its user, for signed-in requests and for a
 *   successful login or refresh (see [logSignedIn]);
 * - `method`, `path`, `status`, and `durationMs`.
 *
 * Bodies, headers other than `X-Session-Id`, and query strings are never logged, so tokens and
 * passwords never reach the logs.
 */
val RequestLogging = createApplicationPlugin("RequestLogging") {
    on(CallSetup) { call ->
        val requestId = UUID.randomUUID().toString()
        call.attributes.put(StartKey, System.nanoTime())
        call.attributes.put(RequestIdKey, requestId)
        call.response.header(ApiHeaders.REQUEST_ID, requestId)
    }
    on(ResponseSent) { call -> call.writeRequestLog() }
}

/**
 * Records the sign-in session of a request that has no access token yet, so its log line shows it.
 * Used by login and refresh, which open or continue a session.
 */
fun ApplicationCall.logSignedIn(userId: UUID, sessionId: UUID) {
    attributes.put(SignedInKey, SignedIn(userId, sessionId))
}

private data class SignedIn(val userId: UUID, val sessionId: UUID)

private val StartKey = AttributeKey<Long>("RequestLogging.start")
private val RequestIdKey = AttributeKey<String>("RequestLogging.requestId")
private val SignedInKey = AttributeKey<SignedIn>("RequestLogging.signedIn")

private val logger = LoggerFactory.getLogger("com.ricardofrango.firebook.RequestLog")

// Only the canonical form, so a client cannot put arbitrary text into the logs
private val uuidPattern = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

private fun ApplicationCall.writeRequestLog() {
    val signedIn = principal<UserPrincipal>()?.let { SignedIn(it.userId, it.sessionId) } ?: attributes.getOrNull(SignedInKey)
    val method = request.httpMethod.value
    val path = request.path()
    val status = response.status()?.value
    val durationMs = attributes.getOrNull(StartKey)?.let { (System.nanoTime() - it) / 1_000_000 }
    val fields = listOfNotNull(
        attributes.getOrNull(RequestIdKey)?.let { "requestId" to it },
        request.header(ApiHeaders.APP_SESSION_ID)?.takeIf(uuidPattern::matches)?.let { "appSessionId" to it.lowercase() },
        signedIn?.let { "sessionId" to it.sessionId.toString() },
        signedIn?.let { "userId" to it.userId.toString() },
        "method" to method,
        "path" to path,
        status?.let { "status" to it.toString() },
        durationMs?.let { "durationMs" to it.toString() },
    )
    fields.forEach { (key, value) -> MDC.put(key, value) }
    try {
        val message = "$method $path ${status ?: "-"} ${durationMs ?: "-"} ms"
        if (status != null && status >= 500) logger.warn(message) else logger.info(message)
    } finally {
        fields.forEach { (key, _) -> MDC.remove(key) }
    }
}
