package com.example.stismartlib.support

import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.LibraryApi
import com.example.stismartlib.session.SessionStorage
import com.example.stismartlib.session.StoredSession
import com.example.stismartlib.data.models.UserType
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/** In-memory [SessionStorage] with the same rules as the encrypted store. */
class FakeSessionStore(private var stored: StoredSession? = null) : SessionStorage {
    override fun getToken(): String? = stored?.token

    override fun getSession(): StoredSession? = stored

    override fun save(token: String, accountId: Int, schoolId: String, fullName: String?, role: String) {
        stored = StoredSession(token, accountId, schoolId, fullName?.takeIf { it.isNotBlank() } ?: schoolId, role)
    }

    override fun updateToken(token: String) {
        stored = stored?.copy(token = token)
    }

    override fun clear() {
        stored = null
        refresh = null
        expiresAt = null
    }

    private var deviceCookie: String? = null

    /** Like the real store, the device cookie survives [clear]. */
    override fun deviceCookie(): String? = deviceCookie

    override fun saveDeviceCookie(cookie: String) {
        deviceCookie = cookie
    }

    private var refresh: String? = null
    private var expiresAt: Long? = null

    override fun refreshToken(): String? = refresh

    override fun accessExpiresAt(): Long? = expiresAt

    @Synchronized
    override fun saveRefresh(refreshToken: String?, accessExpiresAt: Long?) {
        if (stored == null) return
        refresh = refreshToken
        expiresAt = if (refreshToken == null) null else accessExpiresAt
    }

    @Synchronized
    override fun rotate(expectedRefresh: String, accessToken: String, refreshToken: String, accessExpiresAt: Long?): Boolean {
        if (stored == null || refresh != expectedRefresh) return false
        stored = stored?.copy(token = accessToken)
        refresh = refreshToken
        expiresAt = accessExpiresAt
        return true
    }

    override fun userType(): UserType = UserType.fromServerRole(stored?.role)
}

/** Synthetic identity only; never a real student's data. */
fun signedInSession(token: String = "token-a"): StoredSession =
    StoredSession(token, accountId = 1, schoolId = "TEST0001", fullName = "Test Student", role = "Student")

/** Synthetic identity only; never a real faculty member's data. */
fun signedInFaculty(token: String = "token-f"): StoredSession =
    StoredSession(token, accountId = 2, schoolId = "TEST0002", fullName = "Test Faculty", role = "Faculty")

/** A [LibraryApi] whose server answers every request with the same canned reply. See [routedLibraryApi]. */
fun stubLibraryApi(
    httpCode: Int,
    body: String,
    requestToken: String? = null,
    onRequest: (Request) -> Unit = {},
): LibraryApi = routedLibraryApi(requestToken, onRequest) { _ -> httpCode to body }

/**
 * A [LibraryApi] whose server is a per-request canned reply. The real auth interceptor runs first, so
 * the Authorization header is exactly what production would send; [requestToken] then overrides it to
 * simulate a request sent earlier with an older token. No network is touched.
 *
 * Callers pick replies by the exact request.url.encodedPath (for example "/api/v1/fines/me"). The
 * request carries the real Authorization header, so a test can answer a token-less call as production
 * does. [onRequest] and [reply] run on OkHttp threads at the same time, so test lambdas must be thread-safe.
 */
fun routedLibraryApi(
    requestToken: String? = null,
    onRequest: (Request) -> Unit = {},
    reply: (request: Request) -> Pair<Int, String>,
): LibraryApi {
    val responder = Interceptor { chain ->
        val request = requestToken
            ?.let { chain.request().newBuilder().header("Authorization", "Bearer $it").build() }
            ?: chain.request()
        onRequest(request)
        val (httpCode, body) = reply(request)
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(httpCode)
            .message("stub")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
    }
    val client = OkHttpClient.Builder()
        .addInterceptor(ApiClient.refreshInterceptor)
        .addInterceptor(ApiClient.authInterceptor)
        .addInterceptor(responder)
        .build()
    return Retrofit.Builder()
        .baseUrl("https://example.test/")
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(LibraryApi::class.java)
}
