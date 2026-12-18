package com.example.stismartlib.support

import com.example.stismartlib.push.PushClient
import kotlinx.coroutines.CompletableDeferred
import java.util.concurrent.atomic.AtomicInteger

/** A [PushClient] that never touches Firebase. [gate] holds register() open; [failure] makes it throw. */
class FakePushClient(
    private val supported: Boolean = true,
    private val gate: CompletableDeferred<Unit>? = null,
    private val failure: Throwable? = null,
) : PushClient {
    private val registers = AtomicInteger()
    private val unregisters = AtomicInteger()
    val registerCalls: Int get() = registers.get()
    val unregisterCalls: Int get() = unregisters.get()

    override fun isSupported(): Boolean = supported

    override suspend fun register(): String {
        val call = registers.incrementAndGet()
        gate?.await()
        failure?.let { throw it }
        return "fake-id-%04d".format(call)
    }

    override suspend fun unregister() {
        unregisters.incrementAndGet()
    }
}
