package com.example.stismartlib

import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import com.example.stismartlib.ui.dashboard.qr.AttendanceConfirmation
import com.example.stismartlib.ui.dashboard.qr.AttendanceConfirmationController
import com.example.stismartlib.ui.dashboard.qr.attendanceBlockReason
import com.example.stismartlib.ui.dashboard.qr.retainedAttendanceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import okhttp3.Request
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue

/** Attendance scan confirmation: the user confirms a librarian's QR scan on the phone, like the web prompt. Fake API only. */
class AttendanceConfirmationTest {
    private val requests = ConcurrentLinkedQueue<String>()

    @Volatile
    private var reply: (Request) -> Pair<Int, String> = { 200 to pending(null) }

    private val id = "3f0c2a1e-8b7d-4c6a-9e5f-1a2b3c4d5e6f"

    @Before
    fun setUp() {
        ApiClient.initialize(FakeSessionStore(signedInSession()))
        requests.clear()
        ApiClient.apiOverride = routedLibraryApi(
            onRequest = { r ->
                val body = r.body?.let { b -> Buffer().also { b.writeTo(it) }.readUtf8() }.orEmpty()
                requests.add("${r.method} ${r.url.encodedPath} $body".trim())
            },
            reply = { reply(it) },
        )
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
    }

    private fun request(
        action: String = "Entry",
        state: String = "Pending",
        confirmationId: String = id,
        available: Int = 40,
        entryOpen: Boolean = true,
        allowBorrowing: Boolean = true,
    ) = """{"confirmationId":"$confirmationId","action":"$action","state":"$state",
        "expiresAt":"2026-12-11T10:00:00.000Z","purpose":"",
        "visitor":{"name":"Ana Cruz","schoolId":"02000123456","role":"Student"},
        "occupancy":{"current":10,"capacity":50,"available":$available,"entryOpen":$entryOpen,
          "allowWalkIns":true,"allowBorrowing":$allowBorrowing,"allowPrinting":true,
          "policy":{"servicePurposes":["Book Borrowing","Printing","Photocopy"]}},"result":null}"""

    private fun pending(request: String?, enabled: Boolean = true) =
        """{"success":true,"data":{"enabled":$enabled,"request":${request ?: "null"}}}"""

    private fun envelope(data: String) = """{"success":true,"data":$data}"""

    @Test
    fun `refresh loads the pending entry scan from the confirmations route`() = runBlocking {
        reply = { 200 to pending(request()) }
        val controller = AttendanceConfirmationController()
        controller.refresh()

        val scan = controller.request
        assertNotNull(scan)
        scan!!
        assertEquals(id, scan.id)
        assertTrue(scan.isEntry)
        assertEquals("Ana Cruz", scan.visitorName)
        assertEquals("02000123456", scan.visitorId)
        assertEquals(10, scan.current)
        assertEquals(50, scan.capacity)
        assertEquals(java.time.Instant.parse("2026-12-11T10:00:00Z").toEpochMilli(), scan.expiresAtMillis)
        assertEquals(listOf("GET /api/v1/attendance/confirmations/pending"), requests.toList())
    }

    @Test
    fun `no pending scan or the feature switched off shows nothing`() = runBlocking {
        val controller = AttendanceConfirmationController()
        controller.refresh()
        assertNull(controller.request)

        reply = { 200 to pending(null, enabled = false) }
        controller.refresh()
        assertNull(controller.request)
    }

    @Test
    fun `a scan without an id or with an unknown action is ignored`() = runBlocking {
        reply = { 200 to pending(request(confirmationId = "")) }
        val controller = AttendanceConfirmationController()
        controller.refresh()
        assertNull(controller.request)

        reply = { 200 to pending(request(action = "Teleport")) }
        controller.refresh()
        assertNull(controller.request)
    }

    @Test
    fun `confirming an entry sends the chosen purpose and keeps the confirmed result`() = runBlocking {
        reply = { 200 to pending(request()) }
        val controller = AttendanceConfirmationController()
        controller.refresh()
        controller.purpose = "Study"

        reply = { 200 to envelope(request(state = "Confirmed")) }
        assertTrue(controller.confirm())

        assertEquals("POST /api/v1/attendance/confirmations/$id/confirm {\"purpose\":\"Study\"}", requests.last())
        assertEquals(AttendanceConfirmation.CONFIRMED, controller.request?.state)
        assertNull(controller.error)

        // A confirmed scan stays on screen until dismissed; polling does not replace it.
        requests.clear()
        controller.refresh()
        assertTrue(requests.isEmpty())
        controller.dismiss()
        assertNull(controller.request)
    }

    @Test
    fun `confirming an exit sends an empty purpose`() = runBlocking {
        reply = { 200 to pending(request(action = "Exit")) }
        val controller = AttendanceConfirmationController()
        controller.refresh()
        controller.purpose = "Study"

        reply = { 200 to envelope(request(action = "Exit", state = "Confirmed")) }
        assertTrue(controller.confirm())
        assertEquals("POST /api/v1/attendance/confirmations/$id/confirm {\"purpose\":\"\"}", requests.last())
    }

    @Test
    fun `entry without a purpose is not sent`() = runBlocking {
        reply = { 200 to pending(request()) }
        val controller = AttendanceConfirmationController()
        controller.refresh()
        requests.clear()

        assertFalse(controller.confirm())
        assertTrue(requests.isEmpty())
    }

    @Test
    fun `cancel posts an empty body and closes the prompt`() = runBlocking {
        reply = { 200 to pending(request()) }
        val controller = AttendanceConfirmationController()
        controller.refresh()

        reply = { 200 to envelope(request(state = "Cancelled")) }
        controller.cancel()

        assertEquals("POST /api/v1/attendance/confirmations/$id/cancel {}", requests.last())
        assertNull(controller.request)
    }

    @Test
    fun `a failed confirm keeps the prompt and its error until the next action`() = runBlocking {
        reply = { 200 to pending(request()) }
        val controller = AttendanceConfirmationController()
        controller.refresh()
        controller.purpose = "Study"

        reply = { 409 to """{"success":false,"code":"ATTENDANCE_REQUEST_CLOSED","message":"This scan is no longer pending."}""" }
        assertFalse(controller.confirm())
        assertNotNull(controller.request)
        assertNotNull(controller.error)

        reply = { 200 to pending(request()) }
        controller.refresh()
        assertNotNull("a poll must not hide the action error", controller.error)
    }

    @Test
    fun `a new scan resets the chosen purpose`() = runBlocking {
        reply = { 200 to pending(request()) }
        val controller = AttendanceConfirmationController()
        controller.refresh()
        controller.purpose = "Research"

        controller.refresh()
        assertEquals("Research", controller.purpose)

        reply = { 200 to pending(request(confirmationId = "9a8b7c6d-0000-4000-8000-000000000002")) }
        controller.refresh()
        assertEquals("", controller.purpose)
    }

    @Test
    fun `entry block reasons follow the web prompt`() = runBlocking {
        reply = { 200 to pending(request(available = 0)) }
        val controller = AttendanceConfirmationController()
        controller.refresh()
        val full = controller.request!!
        assertNotNull("seat purposes are blocked when no seats are free", attendanceBlockReason(full, "Study"))
        assertNull("service purposes do not need a seat", attendanceBlockReason(full, "Printing"))

        reply = { 200 to pending(request(entryOpen = false)) }
        controller.refresh()
        assertNotNull(attendanceBlockReason(controller.request!!, "Study"))

        reply = { 200 to pending(request(allowBorrowing = false, confirmationId = "9a8b7c6d-0000-4000-8000-000000000003")) }
        controller.refresh()
        assertNotNull(attendanceBlockReason(controller.request!!, "Book Borrowing"))
        assertNull(attendanceBlockReason(controller.request!!, "Study"))

        reply = { 200 to pending(request(action = "Exit", entryOpen = false, available = 0, confirmationId = "9a8b7c6d-0000-4000-8000-000000000004")) }
        controller.refresh()
        assertNull("exit is never blocked", attendanceBlockReason(controller.request!!, ""))
    }

    @Test
    fun `an expired pending scan cannot be confirmed and says why`() = runBlocking {
        reply = { 200 to pending(request()) }
        val controller = AttendanceConfirmationController(clock = { Long.MAX_VALUE })
        controller.refresh()
        controller.purpose = "Study"
        assertTrue(controller.isExpired())
        requests.clear()

        assertFalse(controller.confirm())
        assertTrue(requests.isEmpty())
        assertNotNull(controller.error)
    }

    @Test
    fun `a scan the server no longer holds open cannot be confirmed`() = runBlocking {
        reply = { 200 to pending(request(state = "Stale")) }
        val controller = AttendanceConfirmationController()
        controller.refresh()
        controller.purpose = "Study"
        requests.clear()

        assertFalse(controller.confirm())
        assertTrue(requests.isEmpty())
    }

    @Test
    fun `a failed cancel keeps the prompt and shows the error`() = runBlocking {
        reply = { 200 to pending(request()) }
        val controller = AttendanceConfirmationController()
        controller.refresh()

        reply = { 500 to """{"success":false,"message":"Server error"}""" }
        controller.cancel()
        assertNotNull(controller.request)
        assertNotNull(controller.error)
    }

    @Test
    fun `the feature switch is remembered so polling can slow down`() = runBlocking {
        val controller = AttendanceConfirmationController()
        reply = { 200 to pending(null, enabled = false) }
        controller.refresh()
        assertFalse(controller.enabled)

        reply = { 200 to pending(null) }
        controller.refresh()
        assertTrue(controller.enabled)
    }

    /** Starts a poll that blocks in the fake server until [release] returns its reply. */
    private fun CoroutineScope.slowPoll(controller: AttendanceConfirmationController, release: () -> Pair<Int, String>): Pair<Job, CountDownLatch> {
        val started = CountDownLatch(1)
        val gate = CountDownLatch(1)
        val earlier = reply
        reply = { r ->
            if (r.method == "GET") {
                started.countDown()
                gate.await(5, TimeUnit.SECONDS)
                release()
            } else {
                earlier(r)
            }
        }
        val job = launch(Dispatchers.Default) { controller.refresh() }
        assertTrue(started.await(5, TimeUnit.SECONDS))
        return job to gate
    }

    @Test
    fun `a poll that started before confirm cannot undo the confirmed result`() = runBlocking {
        reply = { 200 to pending(request()) }
        val controller = AttendanceConfirmationController()
        controller.refresh()
        controller.purpose = "Study"

        val (poll, gate) = slowPoll(controller) { 200 to pending(null) }
        reply = { r -> if (r.method == "POST") 200 to envelope(request(state = "Confirmed")) else 200 to pending(null) }
        assertTrue(controller.confirm())
        gate.countDown()
        poll.join()

        assertEquals(AttendanceConfirmation.CONFIRMED, controller.request?.state)
        assertNull(controller.error)
    }

    @Test
    fun `a poll that fails after confirm does not show an error on the success screen`() = runBlocking {
        reply = { 200 to pending(request()) }
        val controller = AttendanceConfirmationController()
        controller.refresh()
        controller.purpose = "Study"

        val (poll, gate) = slowPoll(controller) { 503 to """{"success":false,"message":"Unavailable"}""" }
        reply = { r -> if (r.method == "POST") 200 to envelope(request(state = "Confirmed")) else 200 to pending(null) }
        assertTrue(controller.confirm())
        gate.countDown()
        poll.join()

        assertEquals(AttendanceConfirmation.CONFIRMED, controller.request?.state)
        assertNull(controller.error)
    }

    @Test
    fun `the retained controller is kept per account and replaced on a new sign-in`() {
        val first = retainedAttendanceController(accountKey = 7)
        assertSame(first, retainedAttendanceController(accountKey = 7))
        assertNotSame(first, retainedAttendanceController(accountKey = 8))
    }
}
