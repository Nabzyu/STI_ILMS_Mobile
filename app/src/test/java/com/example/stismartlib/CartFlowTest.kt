package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import com.example.stismartlib.ui.auth.UserType
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue

/** CLN-01 safety net: the cart rules and the borrow submit, through the public repository API. */
class CartFlowTest {
    private lateinit var repository: LibraryRepository
    private val paths = ConcurrentLinkedQueue<String>()

    @Before
    fun setUp() {
        val store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        paths.clear()
        ApiClient.apiOverride = routedLibraryApi(onRequest = { paths.add(it.url.encodedPath) }, reply = ::reply)
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun ok(data: String) = 200 to """{"success":true,"data":$data}"""

    /** Unknown paths answer 404 so a wrong route fails loudly. */
    private fun reply(request: Request): Pair<Int, String> = when (request.url.encodedPath) {
        "/api/v1/borrow/submit-request" -> ok("""{"instructions":"Claim at the desk"}""")
        "/api/v1/borrowing/history" ->
            ok("""{"items":[{"transactionId":4,"titleId":1,"title":"Test Book One","status":"pending"}]}""")
        else -> 404 to ""
    }

    private fun book(id: String, availableCopies: Int = 1) = Book(
        id = id,
        title = "Test Book $id",
        author = "Test Author",
        isbn = "000$id",
        category = "Test",
        yearPublished = 2020,
        publisher = "Test Press",
        shelfLocation = "T-1",
        availableCopies = availableCopies,
        totalCopies = 1,
        description = "Synthetic test book.",
    )

    @Test
    fun submitBorrowCartClearsTheCartAndReloadsHistory() {
        repository.addToCart(book("1"))

        val instructions = runBlocking { repository.submitBorrowCart() }

        assertEquals("Claim at the desk", instructions)
        assertTrue(repository.cart.isEmpty())
        assertEquals(1, repository.borrowingHistory.size)
        assertEquals(listOf("/api/v1/borrow/submit-request", "/api/v1/borrowing/history"), paths.toList())
    }

    @Test
    fun submitBorrowCartWithAnEmptyCartSendsNothing() {
        val error = assertThrows(ApiException::class.java) { runBlocking { repository.submitBorrowCart() } }

        assertEquals("Your cart is empty.", error.message)
        assertTrue(paths.isEmpty())
    }

    @Test
    fun addToCartReportsSuccessAlreadyInCartAndLimitReached() {
        val first = book("1")

        assertEquals(LibraryRepository.AddToCartResult.Success, repository.addToCart(first))
        assertEquals(LibraryRepository.AddToCartResult.AlreadyInCart, repository.addToCart(first))
        assertEquals(LibraryRepository.AddToCartResult.Success, repository.addToCart(book("2")))
        assertEquals(LibraryRepository.AddToCartResult.LimitReached, repository.addToCart(book("3")))

        assertEquals(2, repository.cart.size)
        assertFalse(repository.canAddToCart())
        assertTrue(repository.isInCart(first.id))
    }

    @Test
    fun facultyHasNoCartLimitBeforeTheCatalogLoads() {
        repository.setUserType(UserType.FACULTY)

        assertNull(repository.cartLimit())
        for (id in listOf("1", "2", "3")) {
            assertEquals(LibraryRepository.AddToCartResult.Success, repository.addToCart(book(id)))
        }
    }

    @Test
    fun removeFromCartAndClearCartEmptyTheCart() {
        assertFalse(repository.allCartItemsAvailable())

        repository.addToCart(book("1"))
        repository.addToCart(book("2"))
        assertTrue(repository.allCartItemsAvailable())

        repository.removeFromCart("1")
        assertEquals(listOf("2"), repository.cart.map { it.book.id })

        repository.clearCart()
        assertTrue(repository.cart.isEmpty())
    }
}
