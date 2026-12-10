package com.example.stismartlib.ui.dashboard.catalog

import androidx.compose.runtime.saveable.rememberSaveable
import com.example.stismartlib.data.isLoadedFor
import com.example.stismartlib.data.shouldOfferLoadMore
import com.example.stismartlib.ui.components.LoadMoreFooter
import com.example.stismartlib.ui.components.rememberLoadMoreState
import com.composables.icons.lucide.*

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.FineStatus
import com.example.stismartlib.data.models.availabilityLabel
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.dashboard.schedule.rememberLibraryOpenStatus
import com.example.stismartlib.ui.components.ElmsCountBadge
import com.example.stismartlib.ui.components.ElmsEmptyState
import com.example.stismartlib.ui.components.ElmsListRow
import com.example.stismartlib.ui.components.ElmsLoadingBlock
import com.example.stismartlib.ui.components.ElmsPillTab
import com.example.stismartlib.ui.components.ElmsPullRefresh
import com.example.stismartlib.ui.components.ElmsSectionCard
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.PortalField
import com.example.stismartlib.ui.components.Shape2Xl
import com.example.stismartlib.ui.components.ShapeXl
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.components.linkInk
import com.example.stismartlib.ui.dashboard.components.BookCatalogGridTile
import com.example.stismartlib.ui.dashboard.components.BookCoverPlaceholder
import com.example.stismartlib.ui.dashboard.components.CatalogViewMode
import com.example.stismartlib.ui.dashboard.components.CatalogViewPrefs
import com.example.stismartlib.ui.dashboard.components.CatalogViewToggle
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.theme.EyebrowStyle
import kotlinx.coroutines.delay

@Composable
fun BookCatalogScreen(
    onBookClick: (String) -> Unit,
    onCartClick: () -> Unit,
    onScheduleClick: (String) -> Unit = {},
) {
    val repository = rememberLibraryRepository()
    val loadMore = rememberLoadMoreState()
    val context = LocalContext.current
    val viewPrefs = remember { CatalogViewPrefs(context) }
    var viewMode by remember { mutableStateOf(viewPrefs.get(CatalogViewPrefs.KEY_BOOKS)) }
    fun setViewMode(mode: CatalogViewMode) {
        viewMode = mode
        viewPrefs.set(CatalogViewPrefs.KEY_BOOKS, mode)
    }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var availabilityFilter by remember { mutableStateOf("All") }
    var category by remember { mutableStateOf("All") }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var refreshError by remember { mutableStateOf<String?>(null) }
    var reloadToken by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        if (repository.bookCategories.isEmpty()) runCatching { repository.loadBookCategories() }
    }
    // Refresh on every entry: a cached balance would keep blocking scheduling after a fine is paid.
    // loadCartState rethrows cancellation and returns null on failure, leaving the old value.
    LaunchedEffect(Unit) { repository.loadCartState() }

    val openStatus = rememberLibraryOpenStatus(repository.librarySchedule)
    val libraryClosed = openStatus.closed
    val unpaidFinesTotal = repository.fines
        .filter { it.paymentStatus == FineStatus.UNPAID }
        .sumOf { it.amount }
    val hasUnpaidFines = hasUnpaidSchedulingBalance(
        cartOutstandingBalance = repository.cartOutstandingBalance,
        clearanceTotalOutstanding = repository.clearance?.totalOutstanding,
        unpaidFinesTotal = unpaidFinesTotal,
    )
    val schedulingEnabled = !libraryClosed && !hasUnpaidFines
    // A server category filters on the server, so pages not loaded yet are included.
    val categoryId = repository.bookCategories.firstOrNull { it.name == category }?.id

    LaunchedEffect(searchQuery, categoryId, reloadToken) {
        // Coming back to the same search keeps the pages already loaded with Load more.
        if (reloadToken == 0 && repository.booksCursor.isLoadedFor(searchQuery.ifBlank { null }, categoryId)) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        loadError = null
        delay(300)
        runCatching { repository.loadBooks(searchQuery.ifBlank { null }, categoryId) }
            .onFailure { error ->
                if (repository.books.isEmpty()) {
                    loadError = userFacingMessage(error, "Unable to load the catalog.")
                }
            }
        loading = false
    }

    val categories = listOf("All") + repository.bookCategories.map { it.name }
        .ifEmpty { repository.books.map { it.category }.distinct() }
    val visible = repository.books.filter { book ->
        val matchesCategory = category == "All" || categoryId != null || book.category == category
        val matchesAvailability = when (availabilityFilter) {
            "Available" -> book.availableCopies > 0
            "Unavailable" -> book.availableCopies == 0
            else -> true
        }
        val matchesSearch =
            "${book.title} ${book.author} ${book.isbn}".contains(searchQuery, ignoreCase = true)
        matchesCategory && matchesAvailability && matchesSearch
    }

    val listContentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp)
    val listSpacing = 8.dp

    Box(modifier = Modifier.fillMaxSize()) {
        ElmsPullRefresh(
            onRefresh = {
                repository.loadBooks(searchQuery.ifBlank { null }, categoryId)
            },
            onRefreshError = { refreshError = it },
        ) {
            if (viewMode == CatalogViewMode.GRID_2) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = listContentPadding,
                    horizontalArrangement = Arrangement.spacedBy(listSpacing),
                    verticalArrangement = Arrangement.spacedBy(listSpacing)
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        BookCatalogHeader()
                    }
                    if (libraryClosed) {
                        item(span = { GridItemSpan(maxLineSpan) }) { CatalogClosedBanner(openStatus.reason) }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        PortalField(
                            label = "",
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "Search title, author, or ISBN...",
                            leadingIcon = Lucide.Search
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        BookCatalogAvailabilityFilters(
                            availabilityFilter = availabilityFilter,
                            onAvailabilityChange = { availabilityFilter = it },
                            totalCount = repository.books.size
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        BookCatalogCategoryFilters(
                            categories = categories,
                            selected = category,
                            onCategoryChange = { category = it }
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        BookCatalogResultsBar(
                            count = visible.size,
                            viewMode = viewMode,
                            onViewModeChange = ::setViewMode
                        )
                    }
                    if (loadError != null) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            ElmsBanner(message = loadError.orEmpty(), tone = ElmsBannerTone.Error)
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            PortalButton(
                                text = "Try again",
                                onClick = { reloadToken += 1 },
                                variant = PortalButtonVariant.Secondary
                            )
                        }
                    }
                    if (refreshError != null) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            ElmsBanner(message = refreshError.orEmpty(), tone = ElmsBannerTone.Error)
                        }
                    }
                    when {
                        loading && repository.books.isEmpty() -> {
                            item(span = { GridItemSpan(maxLineSpan) }) { ElmsLoadingBlock() }
                        }
                        loadError != null && repository.books.isEmpty() -> { /* banner + retry above */ }
                        visible.isEmpty() -> {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                ElmsEmptyState(
                                    title = "No books found",
                                    description = "Try another search or category.",
                                    actionLabel = "Clear filters",
                                    onAction = {
                                        searchQuery = ""
                                        category = "All"
                                        availabilityFilter = "All"
                                    }
                                )
                            }
                        }
                        else -> items(visible, key = { it.id }) { book ->
                            BookCatalogGridTile(
                                book = book,
                                onClick = { onBookClick(book.id) },
                                schedulingEnabled = schedulingEnabled,
                                onScheduleClick = onScheduleClick,
                            )
                        }
                    }
                    if (shouldOfferLoadMore(repository.books.size, repository.booksCursor)) {
                        item(span = { GridItemSpan(maxLineSpan) }) { LoadMoreFooter(loadMore) { repository.loadMoreBooks() } }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = listContentPadding,
                    verticalArrangement = Arrangement.spacedBy(listSpacing)
                ) {
                    item { BookCatalogHeader() }
                    if (libraryClosed) {
                        item { CatalogClosedBanner(openStatus.reason) }
                    }
                    item {
                        PortalField(
                            label = "",
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "Search title, author, or ISBN...",
                            leadingIcon = Lucide.Search
                        )
                    }
                    item {
                        BookCatalogAvailabilityFilters(
                            availabilityFilter = availabilityFilter,
                            onAvailabilityChange = { availabilityFilter = it },
                            totalCount = repository.books.size
                        )
                    }
                    item {
                        BookCatalogCategoryFilters(
                            categories = categories,
                            selected = category,
                            onCategoryChange = { category = it }
                        )
                    }
                    item {
                        BookCatalogResultsBar(
                            count = visible.size,
                            viewMode = viewMode,
                            onViewModeChange = ::setViewMode
                        )
                    }
                    if (loadError != null) {
                        item {
                            ElmsBanner(message = loadError.orEmpty(), tone = ElmsBannerTone.Error)
                        }
                        item {
                            PortalButton(
                                text = "Try again",
                                onClick = { reloadToken += 1 },
                                variant = PortalButtonVariant.Secondary
                            )
                        }
                    }
                    if (refreshError != null) {
                        item {
                            ElmsBanner(message = refreshError.orEmpty(), tone = ElmsBannerTone.Error)
                        }
                    }
                    when {
                        loading && repository.books.isEmpty() -> item { ElmsLoadingBlock() }
                        loadError != null && repository.books.isEmpty() -> { /* banner + retry above */ }
                        visible.isEmpty() -> item {
                            ElmsEmptyState(
                                title = "No books found",
                                description = "Try another search or category.",
                                actionLabel = "Clear filters",
                                onAction = {
                                    searchQuery = ""
                                    category = "All"
                                    availabilityFilter = "All"
                                }
                            )
                        }
                        else -> items(visible, key = { it.id }) { book ->
                            ElmsSectionCard(contentPadding = 8.dp) {
                                ElmsListRow(
                                    title = book.title,
                                    subtitle = "${book.author} · ${book.availabilityLabel()}",
                                    onClick = { onBookClick(book.id) },
                                    leading = {
                                        BookCoverPlaceholder(
                                            title = book.title,
                                            color = Color(book.coverColor),
                                            modifier = Modifier.size(52.dp),
                                            imageUrl = book.coverImageUrl
                                        )
                                    },
                                    trailing = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            StatusBadge(
                                                label = if (book.availableCopies > 0) "Available" else "Reserved",
                                                warning = book.availableCopies == 0
                                            )
                                            if (book.totalCopies > 0) {
                                                IconButton(
                                                    onClick = { onScheduleClick(book.id) },
                                                    enabled = schedulingEnabled,
                                                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Lucide.CalendarDays,
                                                        contentDescription = "Schedule borrowing for ${book.title}",
                                                        tint = linkInk().copy(
                                                            alpha = if (schedulingEnabled) 1f else 0.38f,
                                                        ),
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                    if (shouldOfferLoadMore(repository.books.size, repository.booksCursor)) {
                        item { LoadMoreFooter(loadMore) { repository.loadMoreBooks() } }
                    }
                }
            }
        }

        val cartCount = repository.cart.size
        val fabDescription = if (cartCount > 0) "Book cart, $cartCount items" else "Book cart"
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            FloatingActionButton(
                onClick = onCartClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.semantics { contentDescription = fabDescription }
            ) {
                Icon(Lucide.ShoppingCart, contentDescription = null)
            }
            ElmsCountBadge(
                count = cartCount,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp)
            )
        }
    }
}

/** The web's BookCatalog notice while the library is closed. */
@Composable
private fun CatalogClosedBanner(reason: String?) {
    ElmsBanner(
        tone = ElmsBannerTone.Warning,
        message = "The library is currently closed (${reason.orEmpty()}). " +
            "You can browse the catalog, but borrowing, reservations, and scheduling are disabled until the library reopens.",
    )
}

@Composable
private fun BookCatalogHeader() {
    Column {
        Text(
            "Catalog",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "Search by title, author, or ISBN",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun BookCatalogAvailabilityFilters(
    availabilityFilter: String,
    onAvailabilityChange: (String) -> Unit,
    totalCount: Int
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Availability",
            style = EyebrowStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ElmsPillTab(
                label = "All",
                selected = availabilityFilter == "All",
                onClick = { onAvailabilityChange("All") },
                count = totalCount
            )
            ElmsPillTab(
                label = "Available",
                selected = availabilityFilter == "Available",
                onClick = { onAvailabilityChange("Available") }
            )
            ElmsPillTab(
                label = "Unavailable",
                selected = availabilityFilter == "Unavailable",
                onClick = { onAvailabilityChange("Unavailable") }
            )
        }
    }
}

internal fun filterCatalogCategories(categories: List<String>, query: String): List<String> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return categories
    return categories.filter { it.contains(trimmed, ignoreCase = true) }
}

@Composable
private fun BookCatalogCategoryFilters(
    categories: List<String>,
    selected: String,
    onCategoryChange: (String) -> Unit
) {
    var pickerOpen by remember { mutableStateOf(false) }
    val isFiltered = selected != "All"
    val displayLabel = if (isFiltered) selected else "All categories (${(categories.size - 1).coerceAtLeast(0)})"

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "Category",
            style = EyebrowStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = 48.dp)
                .clip(ShapeXl)
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    width = 1.dp,
                    color = if (isFiltered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    shape = ShapeXl,
                )
                .clickable(
                    role = Role.Button,
                    onClickLabel = "Choose book category",
                    onClick = { pickerOpen = true },
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Lucide.BookOpen,
                contentDescription = null,
                tint = if (isFiltered) linkInk() else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = displayLabel,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = if (isFiltered) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (isFiltered) {
                IconButton(
                    onClick = { onCategoryChange("All") },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Lucide.X,
                        contentDescription = "Clear category filter",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Icon(
                imageVector = Lucide.ChevronDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }

    if (pickerOpen) {
        CategoryPickerDialog(
            categories = categories,
            selected = selected,
            onSelect = { chosen ->
                onCategoryChange(chosen)
                pickerOpen = false
            },
            onDismiss = { pickerOpen = false },
        )
    }
}

@Composable
private fun CategoryPickerDialog(
    categories: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var filterQuery by remember { mutableStateOf("") }
    val matching = remember(categories, filterQuery) {
        filterCatalogCategories(categories, filterQuery)
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.75f),
            shape = Shape2Xl,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Select category",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${matching.size} options",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Lucide.X,
                            contentDescription = "Close category selector",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                PortalField(
                    label = "",
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = "Search categories…",
                    leadingIcon = Lucide.Search,
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (matching.isEmpty()) {
                    ElmsEmptyState(
                        title = "No matching categories",
                        description = "Try a shorter keyword.",
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(matching, key = { it }) { item ->
                            val isSelected = item == selected
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sizeIn(minHeight = 48.dp)
                                    .clip(ShapeXl)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                        else Color.Transparent
                                    )
                                    .clickable(role = Role.Button) { onSelect(item) }
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = if (item == "All") "All categories" else item,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Lucide.Check,
                                        contentDescription = "Selected",
                                        tint = linkInk(),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookCatalogResultsBar(
    count: Int,
    viewMode: CatalogViewMode,
    onViewModeChange: (CatalogViewMode) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "$count resources",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp
        )
        CatalogViewToggle(
            mode = viewMode,
            onModeChange = onViewModeChange
        )
    }
}

@Composable
fun BookListItem(
    book: Book,
    onClick: () -> Unit,
    onCart: () -> Unit = {}
) {
    ElmsSectionCard {
        ElmsListRow(
            title = book.title,
            subtitle = book.author,
            onClick = onClick,
            leading = {
                BookCoverPlaceholder(
                    title = book.title,
                    color = Color(book.coverColor),
                    modifier = Modifier.size(52.dp),
                    imageUrl = book.coverImageUrl
                )
            }
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            PortalButton(
                text = "View details",
                onClick = onClick,
                variant = PortalButtonVariant.Secondary,
                modifier = Modifier.weight(1f)
            )
            PortalButton(
                text = if (book.availableCopies > 0) "Add to list" else "Reserve",
                onClick = onClick,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
