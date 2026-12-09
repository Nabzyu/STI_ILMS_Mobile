package com.example.stismartlib.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.stismartlib.data.models.AddToCartResult
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.BookCategory
import com.example.stismartlib.data.models.BookCopy
import com.example.stismartlib.data.models.BorrowingSchedule
import com.example.stismartlib.data.models.BorrowingScheduleDates
import com.example.stismartlib.data.models.CartItem
import com.example.stismartlib.data.models.CatalogDetails
import com.example.stismartlib.data.models.CatalogDetailsCopy
import com.example.stismartlib.data.models.CatalogDetailsFile
import com.example.stismartlib.data.models.CatalogViewer
import com.example.stismartlib.data.models.Research
import com.example.stismartlib.data.models.Reservation
import com.example.stismartlib.data.models.ReservationEvent
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiConfig
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.network.coverImageUrl
import com.example.stismartlib.network.dto.BookCatalogItemDto
import com.example.stismartlib.network.dto.BorrowRequestReceiptDto
import com.example.stismartlib.network.dto.BorrowSubmitRequest
import com.example.stismartlib.network.dto.BorrowingScheduleDto
import com.example.stismartlib.network.dto.CatalogViewerDto
import com.example.stismartlib.network.dto.CreateBorrowingScheduleRequest
import com.example.stismartlib.network.dto.PublicTitleDto
import com.example.stismartlib.network.dto.ResearchCatalogItemDto
import com.example.stismartlib.network.dto.ReserveRequestDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/** The catalog, the borrow cart and the signed-in account's reservations. */
class CatalogRepository(
    private val auth: AuthSessionRepository,
    private val lists: DashboardListsRepository,
) {
    val cart = mutableStateListOf<CartItem>()
    val books = mutableStateListOf<Book>()
    val research = mutableStateListOf<Research>()
    var booksCursor by mutableStateOf(PageCursor())
        private set
    var researchCursor by mutableStateOf(PageCursor())
        private set
    /** From `meta.viewer` on the last catalog page; null until the catalog has loaded. */
    var catalogViewer by mutableStateOf<CatalogViewer?>(null)
        private set
    val bookCategories = mutableStateListOf<BookCategory>()
    val reservations = mutableStateListOf<Reservation>()
    var reservationsError by mutableStateOf<String?>(null)
        private set
    val borrowingSchedules = mutableStateListOf<BorrowingSchedule>()
    var borrowingSchedulesError by mutableStateOf<String?>(null)
        private set
    /** Unpaid fines/charges reported by `GET api/v1/borrow/cart-state`; null until loaded. */
    var cartOutstandingBalance by mutableStateOf<Double?>(null)
        private set

    /** Preview / demo seed: pretend both catalogs have a second page. */
    internal fun applyPreviewCatalogPaging() {
        booksCursor = PageCursor(1, 2)
        researchCursor = PageCursor(1, 2)
    }

    fun cartLimit(): Int? = cartLimitFor(auth.session.userType, catalogViewer)

    fun canAddToCart(): Boolean {
        val limit = cartLimit() ?: return true
        return cart.size < limit
    }

    fun isInCart(bookId: String): Boolean = cart.any { it.book.id == bookId }

    fun addToCart(book: Book): AddToCartResult {
        if (isInCart(book.id)) return AddToCartResult.AlreadyInCart
        if (!canAddToCart()) return AddToCartResult.LimitReached
        cart.add(CartItem(book = book, isAvailable = book.availableCopies > 0))
        return AddToCartResult.Success
    }

    fun removeFromCart(bookId: String) {
        cart.removeAll { it.book.id == bookId }
    }

    fun clearCart() {
        cart.clear()
    }

    fun allCartItemsAvailable(): Boolean =
        cart.isNotEmpty() && cart.all { it.isAvailable }

    suspend fun loadBooks(query: String? = null, categoryId: Int? = null) = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = {
                val response = ApiClient.api.books(query = query, categoryId = categoryId)
                val (items, pagination) = ApiClient.unwrapPage(response)
                Triple(items.map { it.toBook() }, pagination?.totalPages ?: 1, response.body()?.meta?.viewer)
            },
        ) { (rows, totalPages, viewer) ->
            books.clear()
            books.addAll(rows)
            booksCursor = PageCursor(1, totalPages, query, categoryId)
            viewer?.let { catalogViewer = it.toCatalogViewer() }
        }
    }

    /** Appends the next catalog page of the current search; no-op on the last page. */
    suspend fun loadMoreBooks() = withContext(Dispatchers.IO) {
        val from = booksCursor
        val next = from.takeIf { it.hasMore }?.next() ?: return@withContext
        auth.tracked(fetch = {
            val response = ApiClient.api.books(query = next.query, page = next.page, categoryId = next.categoryId)
            ApiClient.unwrapPage(response) to response.body()?.meta?.viewer
        }) { (page, viewer) ->
            if (booksCursor != from) return@tracked // a new search replaced the list meanwhile
            val (items, pagination) = page
            books.addAll(newItems(books, items.map { it.toBook() }) { it.id })
            booksCursor = next.copy(totalPages = pagination?.totalPages ?: next.totalPages)
            viewer?.let { catalogViewer = it.toCatalogViewer() }
        }
    }

    /** Server category list for the catalog filter; keeps the old list if the call fails. */
    suspend fun loadBookCategories() = withContext(Dispatchers.IO) {
        auth.tracked(fetch = {
            ApiClient.unwrap(ApiClient.api.bookCategories()).mapNotNull { dto ->
                val id = dto.categoryId ?: return@mapNotNull null
                BookCategory(id, dto.categoryName.orEmpty().ifBlank { return@mapNotNull null })
            }
        }) { items ->
            bookCategories.clear()
            bookCategories.addAll(items)
        }
    }

    /** The loaded book, or the server's copy when it is on a page not loaded yet. */
    suspend fun findOrFetchBook(bookId: String): Book? = withContext(Dispatchers.IO) {
        books.find { it.id == bookId }?.let { return@withContext it }
        val titleId = bookId.toIntOrNull() ?: return@withContext null
        ApiClient.unwrap(ApiClient.api.bookOverview(titleId)).toBook()
    }

    /** Always the server's record, like the web's BookOverview; the list copy lacks counts and copies. */
    suspend fun fetchBookOverview(bookId: String): Book? = withContext(Dispatchers.IO) {
        val titleId = bookId.toIntOrNull()?.takeIf { it > 0 } ?: return@withContext null
        ApiClient.unwrap(ApiClient.api.bookOverview(titleId)).toBook()
    }

    /** The web's public catalog record for a title (copyright, programs, copy locations, digital files). */
    suspend fun fetchCatalogDetails(titleId: String): CatalogDetails? = withContext(Dispatchers.IO) {
        val id = titleId.toIntOrNull()?.takeIf { it > 0 } ?: return@withContext null
        ApiClient.unwrap(ApiClient.api.publicTitle(id)).toCatalogDetails()
    }

    /** The loaded research record, or the server's copy when it is on a page not loaded yet. */
    suspend fun findOrFetchResearch(researchId: String): Research? = withContext(Dispatchers.IO) {
        research.find { it.id == researchId }?.let { return@withContext it }
        val id = researchId.toIntOrNull() ?: return@withContext null
        ApiClient.unwrap(ApiClient.api.researchOverview(id)).toResearch()
    }

    private fun CatalogViewerDto.toCatalogViewer() = CatalogViewer(
        activeBookCount = activeBookCount ?: 0,
        bookLimit = bookLimit,
    )

    private fun BookCatalogItemDto.toBook(): Book = Book(
        id = (titleId ?: 0).toString(),
        title = title.orEmpty(),
        author = author.orEmpty(),
        isbn = isbn.orEmpty(),
        category = categoryName.orEmpty().ifBlank { "General" },
        yearPublished = publicationYear ?: 0,
        publisher = publisher.orEmpty().ifBlank { "—" },
        shelfLocation = shelfLocation.orEmpty().ifBlank { "—" },
        availableCopies = availableCopiesCount ?: 0,
        totalCopies = totalCopiesCount ?: 0,
        description = currentAvailabilityStatus.orEmpty(),
        callNumber = callNumber.orEmpty(),
        previewBarcode = previewBarcode?.takeIf { it.isNotBlank() },
        coverImageUrl = coverImageUrl(coverImagePath, ApiConfig.baseUrl),
        borrowedCopies = borrowedCopiesCount ?: 0,
        reservedCopies = reservedCopiesCount ?: 0,
        conditionStatus = currentConditionStatus?.takeIf { it.isNotBlank() },
        availabilityStatus = currentAvailabilityStatus.orEmpty(),
        copies = copies.orEmpty().mapNotNull { copy ->
            val id = copy.copyId ?: return@mapNotNull null
            BookCopy(
                id = id.toString(),
                accession = copy.accessionNumber.orEmpty(),
                barcode = copy.barcode.orEmpty(),
                availability = copy.availability.orEmpty(),
                condition = copy.condition.orEmpty(),
                shelf = copy.shelf.orEmpty(),
                deweyCode = copy.deweyCode?.takeIf { it.isNotBlank() },
                deweyDescription = copy.deweyDescription?.takeIf { it.isNotBlank() },
            )
        },
    )

    private fun PublicTitleDto.toCatalogDetails(): CatalogDetails = CatalogDetails(
        kind = kind.orEmpty(),
        copyrightYear = copyrightYear,
        edition = edition,
        pages = pages,
        resourceType = resourceType,
        programs = programs.orEmpty().mapNotNull { it.name?.takeIf(String::isNotBlank) },
        courses = courses.orEmpty().mapNotNull { it.name?.takeIf(String::isNotBlank) },
        synopsis = synopsis.orEmpty(),
        glossary = glossary.orEmpty(),
        copyCount = copyCount ?: 0,
        available = available ?: 0,
        copies = copies.orEmpty().mapNotNull { copy ->
            val id = copy.id ?: return@mapNotNull null
            CatalogDetailsCopy(
                id = id,
                accession = copy.accession.orEmpty(),
                shelf = copy.shelf.orEmpty(),
                shelfColumn = copy.shelfColumn,
                shelfRow = copy.shelfRow,
                availability = copy.availability.orEmpty(),
                deweyCode = copy.deweyCode?.takeIf { it.isNotBlank() },
                deweyDescription = copy.deweyDescription?.takeIf { it.isNotBlank() },
            )
        },
        files = files.orEmpty().mapNotNull { file ->
            val id = file.id ?: return@mapNotNull null
            CatalogDetailsFile(id, file.name.orEmpty())
        },
    )

    suspend fun loadResearch(query: String? = null) = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = {
                val (items, pagination) = ApiClient.unwrapPage(ApiClient.api.research(query = query))
                items.map { it.toResearch() } to (pagination?.totalPages ?: 1)
            },
        ) { (rows, totalPages) ->
            research.clear()
            research.addAll(rows)
            researchCursor = PageCursor(1, totalPages, query)
        }
    }

    /** Appends the next research page of the current search; no-op on the last page. */
    suspend fun loadMoreResearch() = withContext(Dispatchers.IO) {
        val from = researchCursor
        val next = from.takeIf { it.hasMore }?.next() ?: return@withContext
        auth.tracked(
            fetch = { ApiClient.unwrapPage(ApiClient.api.research(query = next.query, page = next.page)) },
        ) { (items, pagination) ->
            if (researchCursor != from) return@tracked
            research.addAll(newItems(research, items.map { it.toResearch() }) { it.id })
            researchCursor = next.copy(totalPages = pagination?.totalPages ?: next.totalPages)
        }
    }

    private fun ResearchCatalogItemDto.toResearch(): Research = Research(
        id = (titleId ?: 0).toString(),
        title = title.orEmpty(),
        author = authors.orEmpty(),
        category = department.orEmpty().ifBlank { "Research" },
        yearPublished = publicationYear ?: 0,
        abstract = abstractText.orEmpty(),
        shelfLocation = shelfLocation.orEmpty().ifBlank { "—" },
        adviser = adviser.orEmpty(),
        department = department.orEmpty(),
    )

    /**
     * Fetches `GET api/v1/borrow/cart-state` and updates [cartOutstandingBalance] when still signed in as the
     * same account. Returns null on non-cancellation failures without altering existing state.
     */
    suspend fun loadCartState(): Double? = withContext(Dispatchers.IO) {
        val accountId = auth.session.accountId
        val state = orNullOnFailure { ApiClient.unwrap(ApiClient.api.cartState()) } ?: return@withContext null
        synchronized(auth.sessionWriteLock) {
            if (auth.session.isStillSignedInAs(accountId)) {
                cartOutstandingBalance = state.outstandingBalance
                state.outstandingBalance
            } else {
                null
            }
        }
    }

    /**
     * Drops cart titles the server already has an active loan or request for; returns the dropped titles.
     * If the check fails for any reason (route not deployed, offline, bad reply) the cart is left as it is.
     */
    suspend fun syncCartWithServer(): List<String> = withContext(Dispatchers.IO) {
        val accountId = auth.session.accountId
        val state = orNullOnFailure { ApiClient.unwrap(ApiClient.api.cartState()) }
        if (state != null) {
            synchronized(auth.sessionWriteLock) {
                if (auth.session.isStillSignedInAs(accountId)) {
                    cartOutstandingBalance = state.outstandingBalance
                }
            }
        }
        val drop = cartAfterSync(cart.map { it.book.id }, state?.activeTitleIds)
        if (drop.isEmpty()) return@withContext emptyList()
        synchronized(auth.sessionWriteLock) {
            if (!auth.session.isStillSignedInAs(accountId)) return@synchronized emptyList()
            val titles = cart.filter { it.book.id in drop }.map { it.book.title }
            cart.removeAll { it.book.id in drop }
            titles
        }
    }

    /** Stateless read of server-calculated open pickup dates (`GET api/v1/borrowing-schedules/dates`). */
    suspend fun loadBorrowingScheduleDates(): BorrowingScheduleDates = withContext(Dispatchers.IO) {
        val dto = ApiClient.unwrap(ApiClient.api.borrowingScheduleDates())
        BorrowingScheduleDates(
            available = dto.available == true,
            dates = dto.dates.orEmpty().map { it.trim() }.filter { it.isNotEmpty() },
            semesterEnd = dto.semesterEnd?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

    suspend fun loadBorrowingSchedules() = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = {
                // Rows without a usable id cannot be cancelled and would collide on the list key.
                ApiClient.unwrap(ApiClient.api.borrowingSchedules())
                    .filter { (it.scheduleId ?: 0) > 0 }
                    .map { it.toBorrowingSchedule() }
            },
            setError = { borrowingSchedulesError = it },
            fallback = "Scheduled requests could not be loaded.",
        ) { rows ->
            borrowingSchedules.clear()
            borrowingSchedules.addAll(rows)
        }
    }

    suspend fun createBorrowingSchedule(
        titleId: String,
        pickupDate: String,
        clientRequestId: String,
    ): BorrowingSchedule = withContext(Dispatchers.IO) {
        val id = titleId.toIntOrNull()?.takeIf { it > 0 }
            ?: throw ApiException("This book could not be scheduled.")
        val saved = ApiClient.unwrap(
            ApiClient.api.createBorrowingSchedule(
                CreateBorrowingScheduleRequest(
                    titleId = id,
                    pickupDate = pickupDate.trim(),
                    clientRequestId = clientRequestId,
                ),
            ),
        ).toBorrowingSchedule()
        reloadAfterWrite { loadBorrowingSchedules() }
        saved
    }

    suspend fun cancelBorrowingSchedule(scheduleId: String): BorrowingSchedule = withContext(Dispatchers.IO) {
        val id = scheduleId.toIntOrNull()?.takeIf { it > 0 }
            ?: throw ApiException("This schedule could not be updated.")
        val accountId = auth.session.accountId
        val saved = ApiClient.unwrap(ApiClient.api.cancelBorrowingSchedule(id)).toBorrowingSchedule()
        synchronized(auth.sessionWriteLock) {
            if (auth.session.isStillSignedInAs(accountId)) {
                val index = borrowingSchedules.indexOfFirst { it.id == saved.id }
                if (index >= 0) {
                    borrowingSchedules[index] = saved
                }
            }
        }
        reloadAfterWrite { loadBorrowingSchedules() }
        saved
    }

    private fun BorrowingScheduleDto.toBorrowingSchedule(): BorrowingSchedule = BorrowingSchedule(
        id = (scheduleId ?: 0).toString(),
        titleId = (titleId ?: 0).toString(),
        title = title.orEmpty(),
        pickupDate = pickupDate?.trim().orEmpty(),
        status = status.orEmpty(),
        reservationId = reservationId?.toString(),
        reason = reason?.trim()?.takeIf { it.isNotEmpty() },
    )

    suspend fun loadReservations() = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = {
                ApiClient.unwrap(ApiClient.api.reservations()).map { item ->
                    Reservation(
                        id = (item.reservationId ?: 0).toString(),
                        book = Book(
                            id = (item.titleId ?: 0).toString(),
                            title = item.title.orEmpty(),
                            author = item.author.orEmpty(),
                            isbn = "",
                            category = "",
                            yearPublished = 0,
                            publisher = "",
                            shelfLocation = "",
                            availableCopies = 0,
                            totalCopies = 0,
                            description = item.status.orEmpty(),
                            coverImageUrl = coverImageUrl(item.coverImagePath, ApiConfig.baseUrl),
                        ),
                        queuePosition = item.queuePosition ?: 0,
                        dateReserved = item.reservedAt?.trim().orEmpty(),
                        status = item.status.orEmpty(),
                        pickupDeadline = item.pickupDeadline?.trim()?.takeIf { it.isNotEmpty() },
                        scheduledPickupDate = item.scheduledPickupDate?.trim()?.takeIf { it.isNotEmpty() },
                        waitingExpiresAt = item.waitingExpiresAt?.trim()?.takeIf { it.isNotEmpty() },
                        requestKind = item.requestKind,
                        serverStatusLabel = item.statusLabel,
                        instructions = item.instructions,
                        conditionStatus = item.conditionStatus,
                        accessionNumber = item.accessionNumber?.trim()?.takeIf { it.isNotEmpty() },
                        barcode = item.barcode,
                        emailDelayed = item.emailStatus.equals("Failed", ignoreCase = true),
                        events = item.events.orEmpty().mapNotNull { event ->
                            event.status?.takeIf { it.isNotBlank() }?.let {
                                ReservationEvent(it, event.at?.trim().orEmpty())
                            }
                        },
                    )
                }
            },
            setError = { reservationsError = it },
            fallback = "Your reservations could not be loaded.",
        ) { rows ->
            reservations.clear()
            reservations.addAll(rows)
        }
    }

    // One request id per selection, kept across a failed attempt so the server replays a retry instead of duplicating it.
    @Volatile private var cartSubmitKey: Pair<List<Int>, String>? = null
    @Volatile private var reserveSubmitKey: Pair<Int, String>? = null

    private fun <K> keyFor(previous: Pair<K, String>?, selection: K): Pair<K, String> =
        if (previous != null && previous.first == selection) previous else selection to UUID.randomUUID().toString()

    suspend fun submitBorrowCart(): String {
        val titleIds = cart.mapNotNull { it.book.id.toIntOrNull() }
        if (titleIds.isEmpty()) throw ApiException("Your cart is empty.")
        // Chosen before leaving the main thread so two quick taps share one id.
        val attempt = keyFor(cartSubmitKey, titleIds.sorted()).also { cartSubmitKey = it }
        return withContext(Dispatchers.IO) {
            val receipt = ApiClient.unwrap(
                ApiClient.api.submitBorrowRequest(BorrowSubmitRequest(titleIds, requestId = attempt.second)),
            )
            cartSubmitKey = null
            clearCart()
            reloadAfterWrite { lists.loadBorrowingHistory() }
            borrowReceiptMessage(receipt)
        }
    }

    suspend fun reserveBook(book: Book) {
        val titleId = book.id.toIntOrNull()
            ?: throw ApiException("This book could not be reserved.")
        val attempt = keyFor(reserveSubmitKey, titleId).also { reserveSubmitKey = it }
        withContext(Dispatchers.IO) {
            ApiClient.unwrap(
                ApiClient.api.reserveBook(ReserveRequestDto(bookTitleId = titleId, requestId = attempt.second)),
            )
            reserveSubmitKey = null
            reloadAfterWrite { loadReservations() }
        }
    }

    suspend fun cancelReservation(reservationId: String) = withContext(Dispatchers.IO) {
        val id = reservationId.toIntOrNull()?.takeIf { it > 0 }
            ?: throw ApiException("This reservation could not be updated.")
        ApiClient.unwrap(ApiClient.api.cancelReservation(id))
        reloadAfterWrite { loadReservations() }
    }

    internal fun clear() {
        cartSubmitKey = null
        reserveSubmitKey = null
        cart.clear()
        books.clear()
        research.clear()
        catalogViewer = null
        bookCategories.clear()
        booksCursor = PageCursor()
        researchCursor = PageCursor()
        reservations.clear()
        reservationsError = null
        borrowingSchedules.clear()
        borrowingSchedulesError = null
        cartOutstandingBalance = null
    }
}

internal fun borrowReceiptMessage(receipt: BorrowRequestReceiptDto): String {
    val lines = receipt.items.orEmpty()
        .filter { !it.title.isNullOrBlank() }
        .map { item -> "• ${item.title}" + item.statusLabel?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty() }
    return buildString {
        append(receipt.instructions ?: "Your borrow request was submitted. Claim the books at the library desk.")
        if (lines.isNotEmpty()) append("\n\n").append(lines.joinToString("\n"))
        receipt.requestGroupId?.takeIf { it.isNotBlank() }?.let { append("\n\nRequest: ").append(it) }
    }
}
