package com.novaco.luxapi.cobblemon.hooks

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.reactive.ObservableSubscription
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class EventChannelTest {

    private val channel = EventChannel<String>()
    private val received = mutableListOf<String>()

    @Test
    fun `listeners run by priority, then in the order they were added`() {
        channel.subscribeSafely(Priority.LOWEST) { received.add("lowest") }
        channel.subscribeSafely { received.add("first") }
        channel.subscribeSafely { received.add("second") }
        channel.subscribeSafely(Priority.HIGHEST) { received.add("highest") }

        channel.emit("a")

        assertEquals(listOf("highest", "first", "second", "lowest"), received)
    }

    @Test
    fun `a listener is not called after unsubscribe`() {
        val subscription = channel.subscribeSafely { received.add(it) }

        channel.emit("a")
        subscription.unsubscribe()
        channel.emit("b")

        assertEquals(listOf("a"), received)
    }

    @Test
    fun `unsubscribing one of two equal listeners keeps the other`() {
        val listener: (String) -> Unit = { received.add(it) }
        val first = channel.subscribeSafely(listener = listener)
        channel.subscribeSafely(listener = listener)

        first.unsubscribe()
        channel.emit("a")

        assertEquals(listOf("a"), received)
    }

    @Test
    fun `a listener can unsubscribe itself while the event runs`() {
        lateinit var subscription: ObservableSubscription<String>
        subscription = channel.subscribeSafely {
            received.add("once $it")
            subscription.unsubscribe()
        }
        channel.subscribeSafely { received.add("always $it") }

        channel.emit("a")
        channel.emit("b")

        assertEquals(listOf("once a", "always a", "always b"), received)
    }
}
