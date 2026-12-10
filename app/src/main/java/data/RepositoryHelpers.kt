package com.example.stismartlib.data

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import okhttp3.ResponseBody
import retrofit2.Response

internal suspend fun downloadPdf(call: suspend () -> Response<ResponseBody>): ByteArray {
    val response = call()
    if (!response.isSuccessful) {
        val code = ApiClient.endSessionIfNeeded(response)
        throw ApiException(
            message = when (response.code()) {
                404 -> "This feature is not available right now."
                401 -> "Sign-in is required."
                403 -> "You do not have access to this action."
                else -> "Unable to download the receipt."
            },
            code = code,
            httpStatus = response.code(),
        )
    }
    return response.body()?.bytes()
        ?: throw ApiException("The receipt PDF was empty.")
}

internal suspend fun downloadBinaryImage(
    fallbackError: String = "Unable to download the image.",
    call: suspend () -> Response<ResponseBody>,
): ByteArray {
    val response = call()
    if (!response.isSuccessful) {
        val code = ApiClient.endSessionIfNeeded(response)
        throw ApiException(
            message = when (response.code()) {
                404 -> "This image is not available right now."
                401 -> "Sign-in is required."
                403 -> "You do not have access to this image."
                else -> fallbackError
            },
            code = code,
            httpStatus = response.code(),
        )
    }
    return response.body()?.bytes()
        ?: throw ApiException("The image was empty.")
}

/**
 * Reloads a list after a write the server already accepted. A failed reload must not report the write
 * as failed (the user would retry and create a duplicate); the list's own error state shows it instead.
 */
internal suspend fun reloadAfterWrite(load: suspend () -> Unit) {
    try {
        load()
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        // Swallowed on purpose: see the KDoc.
    }
}

internal fun formatDate(value: String?): String? {
    if (value.isNullOrBlank()) return null
    return value.take(10)
}

/**
 * Replaces all items of a [SnapshotStateList] inside one mutable snapshot so concurrent readers on
 * the UI thread never observe an empty intermediate list between `clear()` and `addAll()` (WR-01).
 */
internal fun <T> SnapshotStateList<T>.replaceAllAtomically(rows: List<T>) {
    Snapshot.withMutableSnapshot {
        clear()
        addAll(rows)
    }
}

/** Plain remembered holder for the last non-null item backing an open modal dialog (WR-01). */
internal class RetainedDialogItem<T>(var value: T? = null)

/**
 * Resolves the item backing an open dialog for [selectedId] without disposing the dialog if a
 * background list refresh or filter change temporarily removes the item from the list (WR-01).
 */
internal fun <T> retainSelectedDialogItem(
    selectedId: String?,
    current: T?,
    previous: T?,
    idOf: (T) -> String,
): T? {
    if (selectedId == null) return null
    if (current != null && idOf(current) == selectedId) return current
    return previous?.takeIf { idOf(it) == selectedId }
}
