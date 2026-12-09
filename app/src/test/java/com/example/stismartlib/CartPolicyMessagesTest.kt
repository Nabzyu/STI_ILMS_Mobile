package com.example.stismartlib

import com.example.stismartlib.data.CART_UNAVAILABLE_MESSAGE
import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.cartAddMessage
import com.example.stismartlib.data.cartOutstandingBalanceMessage
import com.example.stismartlib.data.models.AddToCartResult
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.titleAlreadyActiveMessage
import com.example.stismartlib.data.titlesAlreadyActiveMessage
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The web's cart-policy words (book-cart.ts, TitleAlreadyActiveDialog.tsx, BookCart.tsx). Fake API only. */
class CartPolicyMessagesTest {
    private val activeSuffix =
        "Another copy of the same book cannot be borrowed while it is on an active loan or request."

    @Test
    fun alreadyInCart() {
        assertEquals(
            "This book is already in your borrow cart.",
            cartAddMessage(AddToCartResult.AlreadyInCart, 2),
        )
    }

    @Test
    fun limitReached() {
        assertEquals(
            "Your cart can hold 2 books. Remove one before adding another.",
            cartAddMessage(AddToCartResult.LimitReached, 2),
        )
    }

    @Test
    fun successHasNoMessage() {
        assertNull(cartAddMessage(AddToCartResult.Success, 2))
    }

    @Test
    fun oneActiveTitle() {
        assertEquals(
            "You already have Clean code. $activeSuffix",
            titlesAlreadyActiveMessage(listOf("Clean code")),
        )
        assertEquals("You already have Clean code. $activeSuffix", titleAlreadyActiveMessage("Clean code"))
    }

    @Test
    fun severalActiveTitles() {
        assertEquals(
            "You already have these books: A, B. $activeSuffix",
            titlesAlreadyActiveMessage(listOf("A", "B")),
        )
    }

    @Test
    fun noActiveTitlesHasNoMessage() {
        assertNull(titlesAlreadyActiveMessage(emptyList()))
    }

    @Test
    fun balanceMessage() {
        assertEquals(
            "Settle the outstanding library balance of ₱45.50 before borrowing.",
            cartOutstandingBalanceMessage(45.5),
        )
        // The web's toFixed(2): no thousands separator.
        assertEquals(
            "Settle the outstanding library balance of ₱1234.00 before borrowing.",
            cartOutstandingBalanceMessage(1234.0),
        )
    }

    @Test
    fun unavailableWarningIsTheWebsText() {
        assertEquals(
            "One or more books in your cart no longer have an available copy. " +
                "Uncheck or remove unavailable books before checking out.",
            CART_UNAVAILABLE_MESSAGE,
        )
    }

    @Test
    fun syncReturnsTheDroppedTitles() = runBlocking {
        val store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        ApiClient.apiOverride = routedLibraryApi(onRequest = {}, reply = { request ->
            if (request.url.encodedPath == "/api/v1/borrow/cart-state") {
                200 to """{"success":true,"data":{"activeTitleIds":[2],"outstandingBalance":0}}"""
            } else {
                404 to """{"success":false,"code":"NOT_FOUND","message":"Not found."}"""
            }
        })
        val repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        repository.addToCart(book("1", "Kept title"))
        repository.addToCart(book("2", "Held title"))

        val dropped = repository.syncCartWithServer()

        assertEquals(listOf("Held title"), dropped)
        assertEquals(listOf("1"), repository.cart.map { it.book.id })
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun book(id: String, title: String) = Book(
        id = id,
        title = title,
        author = "Author",
        isbn = "123",
        category = "CS",
        yearPublished = 2024,
        publisher = "Pub",
        shelfLocation = "A-1",
        availableCopies = 1,
        totalCopies = 1,
        description = "Desc",
    )
}
