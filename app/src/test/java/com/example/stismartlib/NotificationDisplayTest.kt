package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.NotificationIconKind
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.notificationIconKind
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import com.example.stismartlib.ui.format.formatManilaDateTime
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** UIX-04: notification display rules ported from the web's notification-display.ts. */
class NotificationDisplayTest {
    @After
    fun tearDown() {
        ApiClient.apiOverride = null
    }

    @Test
    fun iconsFollowTheType() {
        assertEquals(NotificationIconKind.Calendar, notificationIconKind("Due Date"))
        assertEquals(NotificationIconKind.Calendar, notificationIconKind("Overdue Penalty"))
        assertEquals(NotificationIconKind.Reservation, notificationIconKind("Reservation Arrival"))
        assertEquals(NotificationIconKind.Printing, notificationIconKind("Printing Update"))
        assertEquals(NotificationIconKind.Announcement, notificationIconKind("Announcement"))
        assertEquals(NotificationIconKind.Bell, notificationIconKind("System"))
        assertEquals(NotificationIconKind.Bell, notificationIconKind(""))
        assertEquals(NotificationIconKind.Bell, notificationIconKind(null))
        // The web matches exactly, so a different case is not a match.
        assertEquals(NotificationIconKind.Bell, notificationIconKind("due date"))
    }

    @Test
    fun dateMatchesTheWebVector() {
        assertEquals("Nov 20, 2026, 10:26 AM", formatManilaDateTime("2026-11-20T02:26:00.000Z"))
        assertEquals("soon", formatManilaDateTime("soon"))
    }

    @Test
    fun itemsKeepTypeAndPriority() {
        val store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        val repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        ApiClient.apiOverride = routedLibraryApi { request ->
            if (request.url.encodedPath == "/api/v1/notifications") {
                200 to """{"success":true,"data":{"items":[
                    {"notificationId":5,"title":"Test print","body":"Ready","type":"Printing Update","priority":"Urgent","isRead":false,"createdAt":"2026-11-20T02:26:00.000Z"},
                    {"notificationId":6,"title":"Test note","body":"Hello","type":"System","priority":"","isRead":true,"createdAt":"2026-11-20T02:26:00.000Z"}
                ]}}"""
            } else {
                404 to """{"success":false}"""
            }
        }

        runBlocking { repository.loadNotifications() }

        val first = repository.notifications[0]
        assertEquals("Printing Update", first.type)
        assertEquals("Urgent", first.priority)
        assertEquals("Nov 20, 2026, 10:26 AM", first.time)
        assertNull("a blank priority shows no chip", repository.notifications[1].priority)
    }
}
