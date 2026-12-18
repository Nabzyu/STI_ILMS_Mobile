package com.example.stismartlib

import com.example.stismartlib.data.loginRequestFor
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.signedInSession
import com.example.stismartlib.support.stubLibraryApi
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LoginRequestBodyTest {
    @After
    fun tearDown() {
        ApiClient.onSessionEnded = null
    }

    private fun asJson(text: String): JsonObject = JsonParser.parseString(text).asJsonObject

    @Test
    fun signInBodyIsSchoolIdPasswordUserPortalAndMobileClient() {
        val json = asJson(Gson().toJson(loginRequestFor(" test0001 ", "pw")))

        assertEquals(setOf("school_id", "password", "portal", "client"), json.keySet())
        assertEquals("mobile", json.get("client").asString)
        assertEquals("TEST0001", json.get("school_id").asString)
        assertEquals("pw", json.get("password").asString)
        assertEquals("user", json.get("portal").asString)
        assertFalse(json.has("login_as"))
    }

    @Test
    fun schoolIdIsTrimmedAndUpperCased() {
        assertEquals("AB123", loginRequestFor(" ab123 ", "pw").schoolId)
    }

    @Test
    fun wireRequestIsAPostToAuthLoginWithThatBodyAndNoBearer() {
        // A previous account's token is still stored; the sign-in request must not carry it.
        ApiClient.initialize(FakeSessionStore(signedInSession("token-a")))
        var recorded: Request? = null
        val api = stubLibraryApi(
            401,
            """{"success":false,"code":"INVALID_CREDENTIALS","message":"Invalid credentials."}""",
            onRequest = { recorded = it },
        )

        runBlocking { api.login(loginRequestFor("TEST0001", "pw")) }

        val request = requireNotNull(recorded)
        assertEquals("POST", request.method)
        assertEquals("/api/v1/auth/login", request.url.encodedPath)
        assertNull(request.header("Authorization"))
        val buffer = Buffer()
        requireNotNull(request.body).writeTo(buffer)
        val wire = asJson(buffer.readUtf8())
        assertNotNull(wire)
        assertEquals(asJson(Gson().toJson(loginRequestFor("TEST0001", "pw"))), wire)
    }

    @Test
    fun aStoredDeviceCookieIsSentAsCookieHeaderAndDeviceSessionId() {
        val cookie = "__Host-library-device-11111111-2222-3333-4444-555555555555=TESTDEVICETOKEN"
        val store = FakeSessionStore(signedInSession("token-a"))
        store.saveDeviceCookie(cookie)
        ApiClient.initialize(store)
        var recorded: Request? = null
        val api = stubLibraryApi(
            401,
            """{"success":false,"code":"INVALID_CREDENTIALS","message":"Invalid credentials."}""",
            onRequest = { recorded = it },
        )

        runBlocking {
            api.login(loginRequestFor("TEST0001", "pw", "11111111-2222-3333-4444-555555555555"), cookie)
        }

        val request = requireNotNull(recorded)
        assertEquals(cookie, request.header("Cookie"))
        assertNull(request.header("Authorization"))
        val buffer = Buffer()
        requireNotNull(request.body).writeTo(buffer)
        val wire = asJson(buffer.readUtf8())
        assertEquals("11111111-2222-3333-4444-555555555555", wire.get("device_session_id").asString)
        assertFalse(wire.has("login_as"))
    }
}
