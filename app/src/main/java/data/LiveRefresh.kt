package com.example.stismartlib.data

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private const val MAX_RETRY_MS = 30_000L
private const val RETRY_BASE_MS = 1_000L
private const val MAX_BACKOFF_STEPS = 5

/** The web's useLiveQuery delay: [everyMs] while healthy, else min(30 s, 1 s x 2^failures). */
internal fun nextPollDelayMs(failures: Int, everyMs: Long): Long =
    if (failures <= 0) everyMs else minOf(MAX_RETRY_MS, RETRY_BASE_MS shl failures.coerceAtMost(MAX_BACKOFF_STEPS))

/**
 * Runs [load], then waits, forever. A failed load keeps the last state (loaders write only on
 * success) and retries sooner with the web's backoff; cancellation always ends the loop. With
 * [enabled] false it returns before the first load, so nothing is sent while signed out.
 */
internal suspend fun pollForever(
    everyMs: Long,
    load: suspend () -> Unit,
    pause: suspend (Long) -> Unit = { delay(it) },
    enabled: Boolean = true,
) {
    if (!enabled) return
    var failures = 0
    while (true) {
        failures = try {
            load()
            0
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            failures + 1
        }
        pause(nextPollDelayMs(failures, everyMs))
    }
}

/**
 * Polls while the screen is at least STARTED (foreground), restarting on resume and stopping on
 * background, account change or leaving composition (D-04). The first load runs at once. Pass
 * repository loaders, which go through auth.tracked, so a late reply after sign-out is dropped (D-06).
 * With [enabled] false (signed out) it sends nothing, and a change of [enabled] restarts it (D-06).
 */
@Composable
fun LiveRefresh(accountId: Int, everyMs: Long, enabled: Boolean = true, load: suspend () -> Unit) {
    val latest by rememberUpdatedState(load)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(accountId, everyMs, enabled) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            pollForever(everyMs, { latest() }, enabled = enabled)
        }
    }
}
