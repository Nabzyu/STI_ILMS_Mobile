package com.example.stismartlib

import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.LibraryApi
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.rules.ExternalResource
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

private const val SIGN_IN_PATH = "/api/v1/auth/login"
private const val SIGN_IN_BODY =
    """{"success":true,"data":{"token":"test-token","tokenType":"Bearer","expiresIn":900,"user":{"id":1,"accountId":1,"schoolId":"TEST0001","fullName":"Test Student","role":"Student"}}}"""
private const val SESSION_EXPIRED_BODY = """{"success":false,"code":"SESSION_EXPIRED","message":"Session expired"}"""
private const val NOT_FOUND_BODY = """{"success":false,"code":"NOT_FOUND","message":"Not found"}"""

/**
 * An on-device fake of the library API. Every call the real Retrofit/OkHttp stack makes goes here through
 * the internal [ApiClient.apiOverride] seam, with the app's own interceptors, so no request reaches production.
 */
class FakeLibraryServer : ExternalResource() {
    val server = MockWebServer()

    /** While true, every path except sign-in answers 401 SESSION_EXPIRED. */
    val expireSession = AtomicBoolean(false)

    override fun before() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath
                return when {
                    path == SIGN_IN_PATH -> reply(200, SIGN_IN_BODY)
                    expireSession.get() -> reply(401, SESSION_EXPIRED_BODY)
                    else -> reply(404, NOT_FOUND_BODY)
                }
            }
        }
        server.start()
        val client = OkHttpClient.Builder()
            .apply { ApiClient.networkInterceptors(false).forEach { addInterceptor(it) } }
            .build()
        ApiClient.apiOverride = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(LibraryApi::class.java)
    }

    override fun after() {
        // The sign-out revoke must still reach the fake server, so the override is cleared only afterwards.
        runBlocking { STIOrmocLibraryApp.instance.libraryRepository.logout()?.join() }
        ApiClient.apiOverride = null
        server.shutdown()
    }

    private fun reply(code: Int, body: String) = MockResponse()
        .setResponseCode(code)
        .setHeader("Content-Type", "application/json")
        .setBody(body)
}
