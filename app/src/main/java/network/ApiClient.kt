package com.example.stismartlib.network

import com.example.stismartlib.BuildConfig
import com.example.stismartlib.network.dto.ApiEnvelope
import com.example.stismartlib.network.dto.PaginationDto
import com.example.stismartlib.session.SessionStorage
import com.example.stismartlib.network.dto.LoginData
import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import com.google.gson.reflect.TypeToken
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {
    private lateinit var sessionStore: SessionStorage
    private val gson = Gson()

    private val defaultApi: LibraryApi by lazy { retrofit.create(LibraryApi::class.java) }

    /** Test seam: unit tests point every repository call at a stub; production code never sets it. */
    @Volatile
    internal var apiOverride: LibraryApi? = null

    val api: LibraryApi get() = apiOverride ?: defaultApi
    val floorPlanApi: FloorPlanApi by lazy { retrofit.create(FloorPlanApi::class.java) }

    /**
     * Called (on the request thread) after a session-ending error has cleared stored credentials.
     * Set once in `STIOrmocLibraryApp.onCreate`, before any request is made.
     */
    var onSessionEnded: ((code: String) -> Unit)? = null

    /**
     * Called (on the request thread) after a request that carried the current token got 403 PASSWORD_CHANGE_REQUIRED.
     * Set once in `STIOrmocLibraryApp.onCreate`.
     */
    var onPasswordChangeRequired: (() -> Unit)? = null

    fun initialize(store: SessionStorage) {
        sessionStore = store
    }

    internal val authInterceptor = Interceptor { chain ->
        val original = chain.request()
        val path = original.url.encodedPath
        val isAuthHandshake = isAuthHandshakePath(path)
        // Only the sign-out revoke sets the header itself; it must reach the server after the store is
        // cleared or holds a newer sign-in's token.
        val token = when {
            isAuthHandshake -> null
            original.header("Authorization") != null -> original.header("Authorization")?.removePrefix("Bearer ")
            ::sessionStore.isInitialized -> sessionStore.getToken()
            else -> null
        }
        val request = if (!token.isNullOrBlank()) {
            original.newBuilder()
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .build()
        } else {
            original.newBuilder()
                .header("Accept", "application/json")
                .removeHeader("Authorization")
                .build()
        }
        chain.proceed(request)
    }

    internal val refreshInterceptor = RefreshInterceptor { if (::sessionStore.isInitialized) sessionStore else null }

    // Only debug logs, and at BASIC: any higher level would print the Authorization header (D-10).
    internal fun networkInterceptors(debug: Boolean): List<Interceptor> =
        if (debug) {
            listOf(
                refreshInterceptor,
                authInterceptor,
                HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC },
            )
        } else {
            listOf(refreshInterceptor, authInterceptor)
        }

    private val okHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .apply { networkInterceptors(BuildConfig.DEBUG).forEach { addInterceptor(it) } }
            .build()
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(ApiConfig.baseUrl)
            .client(okHttp)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    fun <T> unwrap(response: Response<ApiEnvelope<T>>): T {
        val body = response.body()
        if (response.isSuccessful && body?.success == true && body.data != null) {
            return body.data
        }
        val errorEnvelope = parseError(response)
        val rawMessage = errorEnvelope?.message ?: body?.message
        val isAuthHandshake = isAuthHandshakePath(response.raw().request.url.encodedPath)
        val message = sanitizeUserMessage(rawMessage)
            ?: when (response.code()) {
                401 ->
                    if (isAuthHandshake) "Invalid student ID or password."
                    else "Your session has ended. Please sign in again."
                403 -> "Your account is currently deactivated. Please coordinate with the campus librarian."
                429 -> "Too many login attempts. Please wait 15 minutes and try again."
                else -> "The request could not be completed."
            }
        val fieldErrors = errorEnvelope?.details?.errors ?: body?.details?.errors ?: emptyMap()
        // Pass the parsed code: parseError consumes the error body.
        val code = endSessionIfNeeded(response, errorEnvelope?.code ?: body?.code)
        throw ApiException(message, code, fieldErrors, response.code())
    }

    /**
     * Resolves the error code for a failed [response] and, when it ends the session, clears the
     * stored token and fires [onSessionEnded]. Returns the code the caller should report; a
     * session-ending code is returned only after the session actually ended.
     * Throws ApiException(REQUEST_FAILED) when the reply carried an older token.
     * A request sent with no token never matches, so its reply never ends a session.
     */
    fun endSessionIfNeeded(response: Response<*>, serverCode: String? = parseError(response)?.code): String {
        val isAuthHandshake = isAuthHandshakePath(response.raw().request.url.encodedPath)
        val code = resolveErrorCode(serverCode, response.code(), isAuthHandshake)
        if (code == PASSWORD_CHANGE_REQUIRED_CODE && !isAuthHandshake && requestCarriesCurrentToken(response)) {
            onPasswordChangeRequired?.invoke()
        }
        if (!endsSession(code, isAuthHandshake)) return code
        if (!requestCarriesCurrentToken(response)) {
            throw ApiException("The request could not be completed.", httpStatus = response.code())
        }
        if (::sessionStore.isInitialized) sessionStore.clear()
        onSessionEnded?.invoke(code)
        return code
    }

    // A reply belongs to the current session only if its request carried the stored token, so neither a late reply for an older token nor a request sent with no token (after sign-out or a session end) can end, or show sign-in copy to, the session in force now.
    private fun requestCarriesCurrentToken(response: Response<*>): Boolean {
        val sent = response.raw().request.header("Authorization")?.removePrefix("Bearer ")
        val current = if (::sessionStore.isInitialized) sessionStore.getToken() else null
        return sent != null && sent == current
    }

    /** The JWT from this reply's `Set-Cookie`, for servers that no longer put it in the body. */
    fun accessTokenCookie(response: Response<*>): String? =
        accessTokenFromSetCookie(response.headers().values("Set-Cookie"))

    /** The stored device cookie, sent back on the code check so the server knows this device. */
    fun deviceCookie(): String? = if (::sessionStore.isInitialized) sessionStore.deviceCookie() else null

    /** [unwrap] for sign-in replies: fills `token` from the `Set-Cookie` header when the body has none. */
    fun unwrapSignIn(response: Response<ApiEnvelope<LoginData>>): LoginData {
        val data = unwrap(response)
        deviceCookieFromSetCookie(response.headers().values("Set-Cookie"))?.let { sessionStore.saveDeviceCookie(it) }
        return if (data.token.isNullOrBlank()) data.copy(token = accessTokenCookie(response)) else data
    }

    /** Like [unwrap], and also returns `meta.pagination` (catalog and research lists). */
    fun <T> unwrapPage(response: Response<ApiEnvelope<T>>): Pair<T, PaginationDto?> =
        unwrap(response) to response.body()?.meta?.pagination

    /** Like [unwrap], but a successful reply with `data: null` (nothing to show) returns null. */
    fun <T> unwrapOrNull(response: Response<ApiEnvelope<T>>): T? {
        val body = response.body()
        if (response.isSuccessful && body?.success == true && body.data == null) return null
        return unwrap(response)
    }

    private fun parseError(response: Response<*>): ApiEnvelope<Any?>? {
        val raw = response.errorBody()?.string().orEmpty()
        if (raw.isBlank()) return null
        return try {
            val type = object : TypeToken<ApiEnvelope<Any?>>() {}.type
            gson.fromJson<ApiEnvelope<Any?>>(raw, type)
        } catch (_: JsonSyntaxException) {
            null
        }
    }

    /** Drop messages that look like stack traces, HTML, or internal server dump. */
    private fun sanitizeUserMessage(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val lower = raw.lowercase()
        val looksInternal =
            lower.contains("exception") ||
                lower.contains("stack") ||
                lower.contains("sql") ||
                lower.contains("at com.") ||
                lower.contains("traceback") ||
                lower.contains("{") ||
                lower.contains("</")
        return if (looksInternal) null else raw.trim()
    }
}
