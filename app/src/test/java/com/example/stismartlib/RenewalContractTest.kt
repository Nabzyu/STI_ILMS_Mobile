package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.RenewalBlocker
import com.example.stismartlib.data.models.RenewalDecision
import com.example.stismartlib.data.models.RenewalPreflight
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import com.example.stismartlib.ui.dashboard.history.RenewDialogState
import com.example.stismartlib.ui.dashboard.history.confirmRenewal
import com.example.stismartlib.ui.dashboard.history.loadRenewalPreflight
import com.example.stismartlib.ui.dashboard.history.reloadAfterClose
import com.example.stismartlib.ui.dashboard.history.renewalBlockedLines
import com.example.stismartlib.ui.dashboard.history.renewalSentEarlierNotice
import com.example.stismartlib.ui.dashboard.history.renewalsUsedText
import com.example.stismartlib.ui.dashboard.history.renewedNotice
import com.example.stismartlib.ui.dashboard.history.renewedRowLabel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean

/** RNW-01 to RNW-05 and RNW-08: the renewal request contract through the public repository API. */
class RenewalContractTest {
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository

    // OkHttp threads write these while the test thread reads them.
    private val requests = ConcurrentLinkedQueue<String>()
    private val postBodies = ConcurrentLinkedQueue<String>()
    private val posted = AtomicBoolean(false)

    /** A test replaces this to answer a request differently; null falls through to the default table. */
    @Volatile
    private var override: (Request) -> Pair<Int, String>? = { null }

    private val reloadPaths = setOf("/api/v1/borrowing/history", "/api/v1/borrowing/my-books", "/api/v1/notifications")
    private val serverError = 500 to """{"success":false,"code":"SERVER_ERROR","message":"Try again."}"""

    @Before
    fun setUp() {
        store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        requests.clear()
        postBodies.clear()
        posted.set(false)
        override = { null }
        ApiClient.apiOverride = routedLibraryApi(onRequest = ::record, reply = ::reply)
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun record(request: Request) {
        requests.add("${request.method} ${request.url.encodedPath}")
        if (request.method == "POST") {
            posted.set(true)
            postBodies.add(Buffer().also { request.body?.writeTo(it) }.readUtf8())
        }
    }

    private fun ok(data: String) = 200 to """{"success":true,"data":$data}"""

    private fun historyItem(
        status: String = "Borrowed",
        due: String,
        count: Int = 0,
        canRenew: Boolean? = true,
        id: Int = 31,
    ) = """{"transactionId":$id,"titleId":5,"title":"Test Book Renew","status":"$status","dueDate":"$due",""" +
        """"renewalCount":$count,"maxRenewals":2,"canRequestRenewal":$canRenew}"""

    private fun reply(request: Request): Pair<Int, String> = override(request) ?: when (request.url.encodedPath) {
        "/api/v1/borrowing/history" -> {
            val item = if (posted.get()) {
                historyItem(due = "2026-11-27T09:00:00.000Z", count = 1)
            } else {
                historyItem(due = "2026-11-20T09:00:00.000Z")
            }
            ok("""{"items":[$item]}""")
        }
        "/api/v1/borrowing/31/renewals/preflight" -> ok(
            """{"currentDueAt":"2026-11-20T09:00:00.000Z","proposedDueAt":"2026-11-27T09:00:00.000Z",""" +
                """"renewalCount":0,"maxRenewals":2,"blockers":[],"canRequestRenewal":true}""",
        )
        "/api/v1/borrowing/31/renewals" -> ok(
            """{"status":"Approved","decisionSummary":"The loan was renewed successfully.",""" +
                """"newDueAt":"2026-11-27T09:00:00.000Z","blockers":[]}""",
        )
        "/api/v1/borrowing/my-books", "/api/v1/notifications" -> ok("""{"items":[]}""")
        else -> 404 to ""
    }

    @Test
    fun historyRowParsesRenewalFieldsAndOffersRenew() {
        runBlocking { repository.loadBorrowingHistory() }

        val record = repository.borrowingHistory.single()
        assertEquals(0, record.renewalCount)
        assertEquals(2, record.maxRenewals)
        assertTrue(record.canRequestRenewal)
        assertTrue(record.canRenew)
    }

    @Test
    fun approvedRenewalPostsKeyAndReloadsInOrder() = runBlocking {
        repository.loadBorrowingHistory()
        val record = repository.borrowingHistory.single()
        val key = UUID.randomUUID().toString()

        val loaded = loadRenewalPreflight(RenewDialogState()) { repository.preflightRenewal(record.id) }
        assertTrue(loaded.canConfirm)
        val done = confirmRenewal(loaded.copy(busy = true)) { repository.submitRenewal(record.id, key) }

        assertEquals("2026-11-27T09:00:00.000Z", done.renewed?.newDueAt)
        assertNull(done.refusal)
        assertNull(done.error)
        assertEquals(listOf("""{"requestKey":"$key"}"""), postBodies.toList())
        assertEquals(
            listOf(
                "GET /api/v1/borrowing/history",
                "GET /api/v1/borrowing/31/renewals/preflight",
                "POST /api/v1/borrowing/31/renewals",
                "GET /api/v1/borrowing/history",
                "GET /api/v1/borrowing/my-books",
                "GET /api/v1/notifications",
            ),
            requests.toList(),
        )
        assertEquals(1, repository.borrowingHistory.single().renewalCount)
    }

    @Test
    fun approvedNoticeAndUsageCopy() {
        assertEquals(
            "Test Book Renew was renewed until Nov 27, 2026 5:00 PM.",
            renewedNotice("Test Book Renew", "2026-11-27T09:00:00.000Z"),
        )
        assertEquals("Test Book Renew was renewed.", renewedNotice("Test Book Renew", null))
        assertEquals("Renewals: 1 of 2 used", renewalsUsedText(1, 2))
        assertEquals("Renewals: 3 used", renewalsUsedText(3, null))
        assertNull(renewalsUsedText(null, 2))
    }

    @Test
    fun preflightConfirmOnlyWhenEligibleAndIdle() {
        val eligible = runBlocking { loadRenewalPreflight(RenewDialogState()) { repository.preflightRenewal("31") } }
        assertNotNull(eligible.preflight)
        assertTrue(eligible.canConfirm)

        assertFalse(eligible.copy(loading = true).canConfirm)
        assertFalse(eligible.copy(busy = true).canConfirm)
        assertFalse(RenewDialogState(loading = false).canConfirm)
        assertFalse(eligible.copy(preflight = eligible.preflight?.copy(canRequestRenewal = false)).canConfirm)
        val decision = runBlocking { repository.submitRenewal("31", "key-1") }
        assertFalse(eligible.copy(renewed = decision).canConfirm)
        assertFalse(eligible.copy(refusal = decision.copy(status = "Rejected")).canConfirm)
    }

    @Test
    fun historyRowWithoutRenewalFieldsOffersNoRenew() {
        override = { request ->
            if (request.url.encodedPath == "/api/v1/borrowing/history") {
                ok("""{"items":[{"transactionId":31,"titleId":5,"title":"Test Book Renew","status":"Borrowed"}]}""")
            } else {
                null
            }
        }

        runBlocking { repository.loadBorrowingHistory() }

        val record = repository.borrowingHistory.single()
        assertNull(record.renewalCount)
        assertNull(record.maxRenewals)
        assertFalse(record.canRequestRenewal)
        assertFalse(record.canRenew)
    }

    @Test
    fun rowRulesRenewOnlyForBorrowedAndServerAllowed() {
        val due = "2026-11-20T09:00:00.000Z"
        override = { request ->
            if (request.url.encodedPath == "/api/v1/borrowing/history") {
                val items = listOf(
                    historyItem("Overdue", due, id = 1),
                    historyItem("Returned", due, id = 2),
                    historyItem("Pending", due, id = 3),
                    historyItem("Cancelled", due, id = 4),
                    historyItem("Borrowed", due, canRenew = false, id = 5),
                    historyItem("Borrowed", due, canRenew = true, id = 6),
                )
                ok("""{"items":[${items.joinToString(",")}]}""")
            } else {
                null
            }
        }

        runBlocking { repository.loadBorrowingHistory() }

        val renewable = repository.borrowingHistory.associate { it.id to it.canRenew }
        assertEquals(mapOf("1" to false, "2" to false, "3" to false, "4" to false, "5" to false, "6" to true), renewable)
    }

    @Test
    fun requestKeyIsSentAloneAndReusedOnRetry() {
        val key = UUID.randomUUID().toString()

        runBlocking {
            repository.submitRenewal("31", key)
            repository.submitRenewal("31", key)
        }

        val bodies = postBodies.toList()
        assertEquals(2, bodies.size)
        assertEquals(bodies[0], bodies[1])
        assertEquals("""{"requestKey":"$key"}""", bodies[0])
    }

    @Test
    fun requestKeyUuidMatchesServerRule() {
        val rule = Regex("^[A-Za-z0-9_-]{1,64}$")
        repeat(200) {
            val key = UUID.randomUUID().toString()
            assertTrue(key, rule.matches(key))
        }
    }

    @Test
    fun requestKeyBadIdSendsNothing() {
        assertThrows(ApiException::class.java) { runBlocking { repository.submitRenewal("", "key-1") } }
        assertThrows(ApiException::class.java) { runBlocking { repository.submitRenewal("abc", "key-1") } }
        assertThrows(ApiException::class.java) { runBlocking { repository.preflightRenewal("x") } }

        assertTrue(requests.toList().toString(), requests.isEmpty())
    }

    @Test
    fun requestKeyReplayedApprovalIsStillApproved() {
        override = { request ->
            if (request.method == "POST") {
                ok(
                    """{"status":"Approved","idempotent":true,"decisionSummary":"The loan was renewed successfully.",""" +
                        """"newDueAt":"2026-11-27T09:00:00.000Z","blockers":[]}""",
                )
            } else {
                null
            }
        }

        val decision = runBlocking { repository.submitRenewal("31", "key-1") }
        val state = runBlocking { confirmRenewal(RenewDialogState(loading = false, busy = true)) { decision } }

        assertTrue(decision.approved)
        assertNotNull(state.renewed)
        assertNull(state.error)
        assertNull(state.refusal)
    }

    @Test
    fun approvedFailedReloadStillReturnsTheDecision() {
        override = { request -> if (request.url.encodedPath in reloadPaths) serverError else null }

        val state = runBlocking {
            confirmRenewal(RenewDialogState(loading = false, busy = true)) { repository.submitRenewal("31", "key-1") }
        }

        assertNull(state.error)
        assertTrue(state.renewed?.approved == true)
        assertEquals(requests.toList().toString(), 3, requests.count { it.startsWith("GET") })
    }

    @Test
    fun approvedLateReloadAfterSignOutWritesNothing() {
        override = { request ->
            if (request.url.encodedPath in reloadPaths) {
                repository.logout()
                if (request.url.encodedPath == "/api/v1/borrowing/history") {
                    ok("""{"items":[${historyItem(due = "2026-11-27T09:00:00.000Z", count = 1)}]}""")
                } else {
                    ok("""{"items":[{"transactionId":31,"titleId":5,"title":"Test Book Renew","status":"Borrowed"}]}""")
                }
            } else {
                null
            }
        }

        val decision = runBlocking { repository.submitRenewal("31", "key-1") }

        assertTrue(decision.approved)
        assertTrue(repository.borrowingHistory.isEmpty())
        assertTrue(repository.myBooks.isEmpty())
    }

    @Test
    fun errorsCancellationIsRethrown() {
        runBlocking {
            try {
                confirmRenewal(RenewDialogState(busy = true)) { throw CancellationException("cancelled") }
                fail("confirmRenewal swallowed the cancellation")
            } catch (_: CancellationException) {
                // expected
            }
            try {
                loadRenewalPreflight(RenewDialogState()) { throw CancellationException("cancelled") }
                fail("loadRenewalPreflight swallowed the cancellation")
            } catch (_: CancellationException) {
                // expected
            }
        }
    }

    private val waiting = "Another borrower is waiting for this title."

    private fun rejectOnPost(status: String? = "Rejected", summary: String? = waiting) {
        val statusJson = status?.let { """"status":"$it",""" }.orEmpty()
        val summaryJson = summary?.let { """"decisionSummary":"$it",""" }.orEmpty()
        override = { request ->
            if (request.method == "POST") {
                ok(
                    "{$statusJson$summaryJson" +
                        """"blockers":[{"code":"RENEWAL_RESERVATION_WAITING","message":"$waiting"}]}""",
                )
            } else {
                null
            }
        }
    }

    private fun preflightWith(blockersJson: String, canRequest: Boolean) {
        override = { request ->
            if (request.url.encodedPath.endsWith("/preflight")) {
                ok("""{"renewalCount":0,"maxRenewals":2,"blockers":[$blockersJson],"canRequestRenewal":$canRequest}""")
            } else {
                null
            }
        }
    }

    @Test
    fun rejectedReturnsDecisionWithoutReload() {
        rejectOnPost()

        val decision = runBlocking { repository.submitRenewal("31", "key-1") }

        assertFalse(decision.approved)
        assertEquals(waiting, decision.decisionSummary)
        assertEquals(listOf("RENEWAL_RESERVATION_WAITING"), decision.blockers.map { it.code })
        assertEquals(listOf("POST /api/v1/borrowing/31/renewals"), requests.toList())
    }

    @Test
    fun rejectedDisablesConfirmAndShowsNoSuccess() {
        rejectOnPost()
        val ready = RenewDialogState(loading = false, preflight = runBlocking { repository.preflightRenewal("31") })

        val state = runBlocking { confirmRenewal(ready.copy(busy = true)) { repository.submitRenewal("31", "key-1") } }

        assertNotNull(state.refusal)
        assertNull(state.renewed)
        assertFalse(state.canConfirm)
        // The server copies blockers[0].message into decisionSummary; the dialog must not say it twice.
        assertEquals(listOf(waiting), renewalBlockedLines(state))
    }

    @Test
    fun rejectedUnknownStatusIsNotApproved() {
        for (status in listOf("Denied", "", null)) {
            rejectOnPost(status = status)
            val ready = RenewDialogState(loading = false, preflight = runBlocking { repository.preflightRenewal("31") })

            val state = runBlocking { confirmRenewal(ready) { repository.submitRenewal("31", "key-1") } }

            assertFalse("status $status", state.refusal?.approved == true)
            assertNotNull("status $status", state.refusal)
            assertNull("status $status", state.renewed)
        }
    }

    @Test
    fun preflightBlockersKeepServerOrder() {
        preflightWith(
            """{"code":"B1","message":"First reason."},{"code":"B2","message":"Second reason."},""" +
                """{"code":"B4","message":"  "},{"code":"B3","message":"Third reason."},""" +
                """{"code":"B5","message":"Broken {internal} text"}""",
            canRequest = false,
        )

        val state = runBlocking { loadRenewalPreflight(RenewDialogState()) { repository.preflightRenewal("31") } }

        assertEquals(listOf("B1", "B2", "B3", "B5"), state.preflight?.blockers?.map { it.code })
        assertFalse(state.canConfirm)
        assertEquals(
            listOf("First reason.", "Second reason.", "Third reason.", "This loan cannot be renewed right now."),
            renewalBlockedLines(state),
        )
    }

    @Test
    fun preflightNotEligibleWithoutBlockersShowsFallback() {
        preflightWith("", canRequest = false)

        val state = runBlocking { loadRenewalPreflight(RenewDialogState()) { repository.preflightRenewal("31") } }

        assertFalse(state.canConfirm)
        assertEquals(listOf("This loan cannot be renewed right now."), renewalBlockedLines(state))
    }

    @Test
    fun preflightEligibleShowsNoBlockedLines() {
        val state = runBlocking { loadRenewalPreflight(RenewDialogState()) { repository.preflightRenewal("31") } }

        assertTrue(state.canConfirm)
        assertTrue(renewalBlockedLines(state).isEmpty())
        assertTrue(renewalBlockedLines(RenewDialogState()).isEmpty())
    }

    private fun failPost(status: Int, code: String, message: String) {
        override = { request ->
            if (request.method == "POST") status to """{"success":false,"code":"$code","message":"$message"}""" else null
        }
    }

    private fun confirmOnce(state: RenewDialogState, key: String = "key-1") =
        runBlocking { confirmRenewal(state.copy(busy = true)) { repository.submitRenewal("31", key) } }

    private fun eligible() = runBlocking { loadRenewalPreflight(RenewDialogState()) { repository.preflightRenewal("31") } }

    @Test
    fun errorsRateLimitKeepsServerCopy() {
        val message = "Too many renewal requests. Please wait 15 minutes."
        failPost(429, "RENEWAL_RATE_LIMITED", message)
        val ready = eligible()

        val first = confirmOnce(ready)
        val second = confirmOnce(first)

        assertEquals(message, first.error)
        assertNotNull(first.preflight)
        assertTrue(first.canConfirm)
        assertFalse(first.stopped)
        assertEquals(2, postBodies.size)
        assertEquals(postBodies.first(), postBodies.last())
        assertNotNull(second.error)
    }

    @Test
    fun errorsLibraryClosedKeepsSessionAndCopy() {
        val message = "The library is currently closed (Sunday). Student and faculty accounts are in view-only mode."
        failPost(403, "LIBRARY_CLOSED_VIEW_ONLY", message)

        val state = confirmOnce(eligible())

        assertEquals(message, state.error)
        assertTrue(state.canConfirm)
        assertTrue(repository.session.isAuthenticated)
        assertNotNull(store.getToken())
    }

    @Test
    fun errorsKeyConflictMapsToCloseAndRetryCopy() {
        failPost(409, "RENEWAL_REQUEST_KEY_CONFLICT", "This request key is already in use.")

        val state = confirmOnce(eligible())

        assertEquals("This renewal could not be completed. Close this window and try again.", state.error)
        assertTrue(state.stopped)
        assertFalse(state.canConfirm)
    }

    @Test
    fun errorsFinalCodesStopConfirm() {
        val cases = listOf(
            Triple(409, "RENEWAL_CONCURRENT_UPDATE", "The loan changed during renewal. No changes were made."),
            Triple(404, "RENEWAL_LOAN_NOT_FOUND", "This loan was not found."),
        )
        for ((status, code, message) in cases) {
            failPost(status, code, message)

            val state = confirmOnce(eligible())

            assertEquals(code, message, state.error)
            assertTrue(code, state.stopped)
            assertFalse(code, state.canConfirm)
        }
    }

    @Test
    fun errorsServerFailureStaysRetryable() {
        failPost(500, "SERVER_ERROR", "Try again.")

        val state = confirmOnce(eligible())

        assertNotNull(state.error)
        assertFalse(state.stopped)
        assertTrue(state.canConfirm)
    }

    @Test
    fun errorsOfflineShowsOfflineCopy() {
        override = { request -> if (request.method == "POST") throw java.io.IOException("no route") else null }

        val state = confirmOnce(eligible())

        assertEquals("Unable to reach the library service. Check your internet connection and try again.", state.error)
        assertTrue(state.canConfirm)
    }

    @Test
    fun errorsPreflightFailureLeavesConfirmDisabled() {
        override = { request -> if (request.url.encodedPath.endsWith("/preflight")) serverError else null }

        val state = eligible()

        assertNotNull(state.error)
        assertFalse(state.loading)
        assertNull(state.preflight)
        assertFalse(state.canConfirm)
    }

    @Test
    fun rowRulesRenewedLabelNeedsBothCounts() {
        assertEquals("Renewed 1 of 2", renewedRowLabel(1, 2))
        assertEquals("Renewed 0 of 2", renewedRowLabel(0, 2))
        // Shown as the server sends it: a faculty row can exceed the student limit.
        assertEquals("Renewed 2 of 1", renewedRowLabel(2, 1))
        assertNull(renewedRowLabel(null, 2))
        assertNull(renewedRowLabel(1, null))
        assertNull(renewedRowLabel(null, null))
    }

    @Test
    fun lostReplyThenCloseShowsTheRenewedLoan() {
        runBlocking { repository.loadBorrowingHistory() }
        // The server saw the POST (record() runs first) but its reply never arrived; from then on it shows the new state.
        override = { request ->
            val path = request.url.encodedPath
            when {
                request.method == "POST" -> throw java.io.IOException("connection reset")
                posted.get() && path == "/api/v1/borrowing/31/renewals/preflight" -> ok(
                    """{"currentDueAt":"2026-11-27T09:00:00.000Z","proposedDueAt":null,"renewalCount":2,"maxRenewals":2,""" +
                        """"blockers":[{"code":"RENEWAL_LIMIT_REACHED","message":"This loan has reached its renewal limit."}],""" +
                        """"canRequestRenewal":false}""",
                )
                posted.get() && path == "/api/v1/borrowing/history" -> ok(
                    """{"items":[${historyItem(due = "2026-11-27T09:00:00.000Z", count = 2, canRenew = false)}]}""",
                )
                else -> null
            }
        }

        val lost = confirmOnce(eligible())

        assertEquals("Unable to reach the library service. Check your internet connection and try again.", lost.error)
        assertNull(lost.renewed)
        assertNull(lost.refusal)
        assertTrue(reloadAfterClose(requestSent = true, state = lost))

        val rebuilt = runBlocking {
            loadRenewalPreflight(RenewDialogState(sentEarlier = true)) { repository.preflightRenewal("31") }
        }
        assertFalse(rebuilt.canConfirm)
        assertTrue(renewalBlockedLines(rebuilt).isEmpty())
        assertEquals(
            "Your renewal request may already have been recorded. Close this window to refresh your loans.",
            renewalSentEarlierNotice(rebuilt),
        )
        assertTrue(reloadAfterClose(true, rebuilt))

        requests.clear()
        runBlocking { repository.reloadAfterRenewal() }

        assertEquals(
            listOf("GET /api/v1/borrowing/history", "GET /api/v1/borrowing/my-books", "GET /api/v1/notifications"),
            requests.toList(),
        )
        val row = repository.borrowingHistory.single()
        assertEquals("2026-11-27", row.dueDate)
        assertEquals(2, row.renewalCount)
        assertFalse(row.canRenew)
    }

    @Test
    fun sentEarlierShowsNoticeInsteadOfBlocked() {
        val blocker = RenewalBlocker("RENEWAL_LIMIT_REACHED", "This loan has reached its renewal limit.")
        val ineligible = RenewalPreflight(null, null, 2, 2, listOf(blocker), canRequestRenewal = false)
        val rejected = RenewalDecision("Rejected", "No renewals left.", null, listOf(blocker))
        val approved = RenewalDecision("Approved", null, "2026-11-27T09:00:00.000Z", emptyList())

        val sent = RenewDialogState(loading = false, preflight = ineligible, sentEarlier = true)
        assertTrue(renewalBlockedLines(sent).isEmpty())
        assertNotNull(renewalSentEarlierNotice(sent))

        val fresh = sent.copy(sentEarlier = false)
        assertEquals(listOf(blocker.message), renewalBlockedLines(fresh))
        assertNull(renewalSentEarlierNotice(fresh))

        val refused = sent.copy(refusal = rejected)
        assertEquals(listOf("No renewals left.", blocker.message), renewalBlockedLines(refused))
        assertNull(renewalSentEarlierNotice(refused))

        assertNull(renewalSentEarlierNotice(sent.copy(renewed = approved)))
    }

    @Test
    fun closeReloadsOnlyWhenTheOutcomeIsUnknown() {
        val rejected = RenewalDecision("Rejected", "No.", null, emptyList())
        val approved = RenewalDecision("Approved", null, "2026-11-27T09:00:00.000Z", emptyList())

        assertFalse(reloadAfterClose(false, RenewDialogState(loading = false)))
        assertFalse(reloadAfterClose(true, RenewDialogState(loading = false, refusal = rejected)))
        assertFalse(reloadAfterClose(true, RenewDialogState(loading = false, renewed = approved)))
        assertTrue(reloadAfterClose(true, RenewDialogState(loading = false, error = "x")))
        assertTrue(reloadAfterClose(true, RenewDialogState(sentEarlier = true)))
    }

    @Test
    fun reloadAfterRenewalSwallowsReloadFailures() {
        override = { request -> if (request.url.encodedPath in reloadPaths) serverError else null }

        runBlocking { repository.reloadAfterRenewal() }

        assertEquals(3, requests.count { it.startsWith("GET ") && it.substringAfter(' ') in reloadPaths })
    }
}
