package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

/** CLN-01 safety net: saveProfile writes the reloaded identity back to the profile, session and store. */
class ProfileSaveTest {
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository

    @Before
    fun setUp() {
        store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun ok(data: String) = 200 to """{"success":true,"data":$data}"""

    private val profileJson =
        """{"account_id":1,"school_id":"TEST0001","first_name":"Test","last_name":"Student Two",""" +
            """"full_name":"Test Student Two","role":"Student"}"""

    private fun route(patchStatus: Int): (Request) -> Pair<Int, String> = { request ->
        when {
            request.url.encodedPath != "/api/v1/profile/me" -> 404 to ""
            request.method == "PATCH" && patchStatus != 200 ->
                patchStatus to """{"success":false,"code":"SERVER_ERROR","message":"Try again."}"""
            request.method == "PATCH" -> ok("""{"id":1,"changed_fields":["last_name"]}""")
            else -> ok(profileJson)
        }
    }

    @Test
    fun saveProfileUpdatesProfileSessionAndStoredIdentity() {
        ApiClient.apiOverride = routedLibraryApi(reply = route(patchStatus = 200))

        runBlocking { repository.saveProfile("Test", "Student Two", null, null) }

        assertEquals("Test Student Two", repository.profile?.fullName)
        assertEquals("Test Student Two", repository.session.userName)
        assertEquals("Test Student Two", store.getSession()?.fullName)
        assertEquals("token-a", store.getToken())
        assertFalse(repository.isProfileSaving)
        assertEquals(null, repository.profileActionError)
    }

    @Test
    fun aFailedSaveSetsTheActionErrorAndKeepsTheSession() {
        ApiClient.apiOverride = routedLibraryApi(reply = route(patchStatus = 500))
        val before = repository.session

        assertThrows(ApiException::class.java) {
            runBlocking { repository.saveProfile("Test", "Student Two", null, null) }
        }

        assertFalse(repository.isProfileSaving)
        assertNotNull(repository.profileActionError)
        assertEquals(before, repository.session)
    }
}
