package com.example.stismartlib.network

import com.example.stismartlib.network.dto.ApiEnvelope
import com.example.stismartlib.network.dto.RefreshData
import com.example.stismartlib.network.dto.RefreshRequest
import com.example.stismartlib.session.SessionStorage
import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import com.google.gson.reflect.TypeToken
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException

private const val API_PREFIX = "api/v1/"
private const val PEEK_LIMIT_BYTES = 8L * 1024
private const val UNAUTHORIZED = 401
private const val JWT_INVALID = "JWT_INVALID"

// Covers clock skew; the 401 fallback covers the rest.
private const val REFRESH_LEEWAY_MS = 60_000L

/**
 * Application interceptor, first in the chain: a protected request whose access token is about to expire,
 * or is answered 401 JWT_INVALID, makes one `POST /auth/refresh` with the stored refresh token and stores
 * the new pair; the 401 case is then retried once. At most one refresh attempt per request. Sessions with no refresh token (a server without refresh) pass through untouched.
 */
internal class RefreshInterceptor(private val store: () -> SessionStorage?) : Interceptor {
    private enum class Outcome { Refreshed, Rejected, Stale, Transient }

    private val lock = Any()

    /** The last refresh token the server rejected; never sent again. Read and written under [lock]. */
    @Volatile
    private var rejectedRefresh: String? = null

    /** Test seam: the interceptor is a process-wide singleton, so unit tests start each case with no memory. */
    internal fun forgetRejectedRefresh() = synchronized(lock) { rejectedRefresh = null }
    private val gson = Gson()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val storage = store()
        // A request that sets its own Authorization is the legacy sign-out revoke: it never refreshes.
        if (storage == null ||
            isAuthHandshakePath(request.url.encodedPath) ||
            request.header("Authorization") != null ||
            storage.refreshToken() == null
        ) {
            return chain.proceed(request)
        }
        val sentToken = storage.getToken()
        val accountId = storage.getSession()?.accountId
        val expiresAt = storage.accessExpiresAt()
        val upFront = if (expiresAt != null && expiresAt - System.currentTimeMillis() < REFRESH_LEEWAY_MS) {
            refreshOnce(chain, request, storage, sentToken, accountId)
        } else {
            null
        }
        val response = chain.proceed(request)
        if (response.code != UNAUTHORIZED || !isRefreshable(response)) return response
        when (upFront) {
            null -> Unit
            // A refresh the server never judged must not turn into a sign-out through the old token's 401 (D-09).
            Outcome.Transient -> {
                response.close()
                throw IOException("Session renewal unavailable")
            }
            // Already tried once for this request.
            else -> return response
        }
        if (request.body?.isOneShot() == true) return response
        return when (refreshOnce(chain, request, storage, sentToken, accountId)) {
            Outcome.Refreshed -> {
                response.close()
                chain.proceed(request)
            }
            // The original 401 goes to ApiClient.unwrap, which ends the session only for the current token.
            Outcome.Rejected, Outcome.Stale -> response
            Outcome.Transient -> {
                response.close()
                throw IOException("Session renewal unavailable")
            }
        }
    }

    /** Only an invalid or missing access token is worth a refresh; peeks so unwrap can still read the body. */
    private fun isRefreshable(response: Response): Boolean {
        val raw = response.peekBody(PEEK_LIMIT_BYTES).string()
        if (raw.isBlank()) return true
        val code = try {
            gson.fromJson<ApiEnvelope<Any?>>(raw, object : TypeToken<ApiEnvelope<Any?>>() {}.type)?.code
        } catch (_: JsonSyntaxException) {
            null
        }
        return code.isNullOrBlank() || code == JWT_INVALID
    }

    /** One refresh at a time: requests that arrive meanwhile wait, then reuse the token this call stored (D-08). */
    private fun refreshOnce(
        chain: Interceptor.Chain,
        request: Request,
        storage: SessionStorage,
        sentToken: String?,
        accountId: Int?,
    ): Outcome = synchronized(lock) {
        if (storage.getToken() != sentToken) {
            val current = storage.getSession()
            return if (current != null && current.accountId == accountId) Outcome.Refreshed else Outcome.Stale
        }
        val used = storage.refreshToken() ?: return Outcome.Stale
        if (used == rejectedRefresh) return Outcome.Rejected
        try {
            chain.proceed(refreshRequest(request, used)).use { reply ->
                when {
                    reply.code == 200 -> applyPair(storage, used, reply.body?.string().orEmpty())
                    // 404 is REFRESH_DISABLED (flag rolled back) or an unmounted route: the token was never judged (D-09).
                    reply.code == 404 || reply.code == 408 || reply.code == 429 || reply.code >= 500 -> Outcome.Transient
                    reply.code in 400..499 -> {
                        rejectedRefresh = used
                        Outcome.Rejected
                    }
                    else -> Outcome.Transient
                }
            }
        } catch (_: IOException) {
            Outcome.Transient
        }
    }

    private fun applyPair(storage: SessionStorage, used: String, body: String): Outcome {
        val data = try {
            gson.fromJson<ApiEnvelope<RefreshData>>(body, object : TypeToken<ApiEnvelope<RefreshData>>() {}.type)?.data
        } catch (_: JsonSyntaxException) {
            null
        }
        val token = data?.token?.takeIf { it.isNotBlank() }
        val next = data?.refreshToken?.takeIf { it.isNotBlank() }
        if (token == null || next == null) return Outcome.Transient
        val expiresAt = data.expiresIn?.let { System.currentTimeMillis() + it * 1000L }
        return if (storage.rotate(used, token, next, expiresAt)) Outcome.Refreshed else Outcome.Stale
    }

    /** Same scheme, host and path prefix as [request]; no Authorization (authInterceptor skips handshake paths). */
    private fun refreshRequest(request: Request, refreshToken: String): Request {
        val prefix = request.url.encodedPath.substringBefore(API_PREFIX, "/")
        val url = request.url.newBuilder()
            .encodedPath("$prefix${API_PREFIX}auth/refresh")
            .query(null)
            .fragment(null)
            .build()
        return Request.Builder()
            .url(url)
            .post(gson.toJson(RefreshRequest(refreshToken)).toRequestBody("application/json".toMediaType()))
            .header("Accept", "application/json")
            .build()
    }
}
