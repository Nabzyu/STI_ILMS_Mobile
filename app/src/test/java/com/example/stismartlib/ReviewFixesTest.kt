package com.example.stismartlib

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.Snapshot
import com.example.stismartlib.data.PageCursor
import com.example.stismartlib.data.isLoadedFor
import com.example.stismartlib.data.orNullOnFailure
import com.example.stismartlib.data.replaceAllAtomically
import com.example.stismartlib.data.retainSelectedDialogItem
import com.example.stismartlib.data.shouldOfferLoadMore
import com.google.gson.JsonSyntaxException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewFixesTest {
    @Test
    fun returningToTheSameSearchKeepsLoadedPages() {
        val cursor = PageCursor(page = 3, totalPages = 5, query = "java")
        assertTrue(cursor.isLoadedFor("java"))
        assertFalse(cursor.isLoadedFor(null))
        assertFalse(PageCursor().isLoadedFor(null))
    }

    @Test
    fun loadMoreStaysOfferedWhenFiltersHidePageOne() {
        assertTrue(shouldOfferLoadMore(loadedCount = 50, cursor = PageCursor(1, 3)))
        assertFalse(shouldOfferLoadMore(loadedCount = 0, cursor = PageCursor(1, 3)))
        assertFalse(shouldOfferLoadMore(loadedCount = 50, cursor = PageCursor(3, 3)))
    }

    @Test
    fun malformedCartStateReplyDoesNotCrash() = runBlocking {
        assertNull(orNullOnFailure<List<Long>> { throw JsonSyntaxException("bad body") })
        assertEquals(listOf(7L), orNullOnFailure { listOf(7L) })
    }

    @Test(expected = CancellationException::class)
    fun cancellationStillPropagates(): Unit = runBlocking {
        orNullOnFailure<List<Long>> { throw CancellationException("left screen") }
        Unit
    }

    @Test
    fun retainSelectedDialogItemKeepsOpenDialogAcrossMissingRowsAndClearsOnDismiss() {
        val row1 = "t-1" to "v1"
        val row1Updated = "t-1" to "v2"
        val row2 = "t-2" to "v1"

        // Opening picks the matching row from the list.
        assertEquals(row1, retainSelectedDialogItem("t-1", current = row1, previous = null) { it.first })
        // When a refresh updates the row, the newer version is returned.
        assertEquals(row1Updated, retainSelectedDialogItem("t-1", current = row1Updated, previous = row1) { it.first })
        // When a refresh or filter change removes the row, the last known row stays alive.
        assertEquals(row1Updated, retainSelectedDialogItem("t-1", current = null, previous = row1Updated) { it.first })
        // Dismissing clears the retained item even when a previous item existed.
        assertNull(retainSelectedDialogItem(null, current = row1Updated, previous = row1Updated) { it.first })
        // Switching to a different missing id never shows the old row's dialog.
        assertNull(retainSelectedDialogItem("t-2", current = null, previous = row1Updated) { it.first })
        // Switching to a present row returns it immediately.
        assertEquals(row2, retainSelectedDialogItem("t-2", current = row2, previous = row1Updated) { it.first })
    }

    @Test
    fun replaceAllAtomicallyPublishesOneSnapshotWithoutIntermediateEmptyState() {
        val list = mutableStateListOf("a", "b")
        var applyCount = 0
        var sawEmpty = false
        val handle = Snapshot.registerApplyObserver { applied, _ ->
            if (list in applied) {
                applyCount++
                if (list.isEmpty()) sawEmpty = true
            }
        }
        try {
            list.replaceAllAtomically(listOf("c", "d", "e"))
        } finally {
            handle.dispose()
        }
        assertEquals(1, applyCount)
        assertFalse(sawEmpty)
        assertEquals(listOf("c", "d", "e"), list.toList())
    }
}
