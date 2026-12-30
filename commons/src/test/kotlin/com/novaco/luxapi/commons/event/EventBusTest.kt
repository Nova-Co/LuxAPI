package com.novaco.luxapi.commons.event

import com.novaco.luxapi.commons.captureLogs
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * A simple dummy event used exclusively for testing the EventBus.
 */
class DummyEvent(var wasHandled: Boolean = false) : LuxEvent

/**
 * A mock listener class containing a subscribed method.
 */
class DummyListener {
    @Subscribe
    fun onDummyEvent(event: DummyEvent) {
        event.wasHandled = true
    }
}

/**
 * A listener that increments a shared counter, used to detect lost
 * registrations under concurrent access.
 */
class CountingListener(private val counter: AtomicInteger) {
    @Subscribe
    fun onDummyEvent(event: DummyEvent) {
        counter.incrementAndGet()
    }
}

data class EqualListener(private val counter: AtomicInteger) {
    @Subscribe
    fun onDummyEvent(event: DummyEvent) {
        counter.incrementAndGet()
    }
}

class WrongSignatureListener {
    @Subscribe
    fun noParameter() {
    }

    @Subscribe
    fun notAnEvent(text: String) {
    }
}

class ThrowingListener {
    @Subscribe
    fun onDummyEvent(event: DummyEvent) {
        error("boom")
    }
}

class OtherEvent : LuxEvent

class RecordingListener(private val action: () -> Unit) {
    @Subscribe
    fun onDummyEvent(event: DummyEvent) {
        action()
    }
}

class EventBusTest {

    @BeforeEach
    fun setup() {
        // Clear all listeners before each test to guarantee isolation
        EventBus.clear()
    }

    @Test
    fun `test event subscription and dispatch routing`() {
        val listener = DummyListener()

        // Register the listener to the bus
        EventBus.register(listener)

        // Fire the event (Fixed: using fire() instead of post())
        val event = DummyEvent()
        EventBus.fire(event)

        // Verify the event was intercepted and modified
        assertTrue(event.wasHandled, "The EventBus should correctly route the event to the subscribed method.")
    }

    @Test
    fun `test unregistered listeners do not receive events`() {
        val listener = DummyListener()
        EventBus.register(listener)

        // Immediately unregister
        EventBus.unregister(listener)

        val event = DummyEvent()
        EventBus.fire(event)

        assertFalse(event.wasHandled, "Unregistered listeners should absolutely not receive events.")
    }

    @Test
    fun `test concurrent registration from multiple threads does not lose listeners`() {
        val threadCount = 200
        val counter = AtomicInteger(0)
        val listeners = (1..threadCount).map { CountingListener(counter) }
        val executor = Executors.newFixedThreadPool(16)
        val latch = CountDownLatch(threadCount)

        listeners.forEach { listener ->
            executor.submit {
                try {
                    EventBus.register(listener)
                } finally {
                    latch.countDown()
                }
            }
        }

        assertTrue(latch.await(10, TimeUnit.SECONDS), "All registrations should complete without deadlock")
        executor.shutdown()

        EventBus.fire(DummyEvent())

        assertEquals(
            threadCount,
            counter.get(),
            "Every concurrently-registered listener must receive the event exactly once " +
                "-- a race in EventBus's backing collections silently drops registrations."
        )
    }

    @Test
    fun `registering the same listener twice delivers each event once`() {
        val counter = AtomicInteger(0)
        val listener = CountingListener(counter)

        EventBus.register(listener)
        EventBus.register(listener)
        EventBus.fire(DummyEvent())

        assertEquals(1, counter.get())
    }

    @Test
    fun `equal but separate listeners both receive the event`() {
        val counter = AtomicInteger(0)

        EventBus.register(EqualListener(counter))
        EventBus.register(EqualListener(counter))
        EventBus.fire(DummyEvent())

        assertEquals(2, counter.get())
    }

    @Test
    fun `a subscribed method with a wrong signature is logged`() {
        val logs = captureLogs { EventBus.register(WrongSignatureListener()) }

        assertTrue("noParameter" in logs, logs)
        assertTrue("notAnEvent" in logs, logs)
    }

    @Test
    fun `the log names the exception a listener threw`() {
        EventBus.register(ThrowingListener())

        val logs = captureLogs { EventBus.fire(DummyEvent()) }

        assertTrue("IllegalStateException: boom" in logs, logs)
        assertFalse("InvocationTargetException" in logs, logs)
    }

    @Test
    fun `a subscribed function receives only events of exactly its class`() {
        val dummies = mutableListOf<DummyEvent>()
        val others = mutableListOf<OtherEvent>()
        EventBus.subscribe<DummyEvent> { dummies += it }
        EventBus.subscribe(OtherEvent::class.java) { others += it }

        val event = DummyEvent()
        EventBus.fire(event)

        assertEquals(listOf(event), dummies)
        assertTrue(others.isEmpty())
    }

    @Test
    fun `functions and annotated listeners run in the order they were registered`() {
        val order = mutableListOf<Int>()
        EventBus.subscribe<DummyEvent> { order += 1 }
        EventBus.register(RecordingListener { order += 2 })
        EventBus.subscribe<DummyEvent> { order += 3 }

        EventBus.fire(DummyEvent())

        assertEquals(listOf(1, 2, 3), order)
    }

    @Test
    fun `an unsubscribed function gets no more events, and unsubscribing twice is safe`() {
        var first = 0
        var second = 0
        val subscription = EventBus.subscribe<DummyEvent> { first++ }
        EventBus.subscribe<DummyEvent> { second++ }
        EventBus.fire(DummyEvent())

        subscription.unsubscribe()
        subscription.unsubscribe()
        EventBus.fire(DummyEvent())

        assertEquals(1, first)
        assertEquals(2, second)
    }

    @Test
    fun `a function can unsubscribe itself while handling an event`() {
        var first = 0
        var second = 0
        lateinit var subscription: EventSubscription
        subscription = EventBus.subscribe<DummyEvent> {
            first++
            subscription.unsubscribe()
        }
        EventBus.subscribe<DummyEvent> { second++ }

        repeat(2) { EventBus.fire(DummyEvent()) }

        assertEquals(1, first)
        assertEquals(2, second)
    }

    @Test
    fun `a function that throws is logged and does not stop the others`() {
        var count = 0
        EventBus.subscribe<DummyEvent> { throw AssertionError("boom") }
        EventBus.subscribe<DummyEvent> { count++ }

        val logs = captureLogs { EventBus.fire(DummyEvent()) }

        assertEquals(1, count)
        assertTrue("AssertionError: boom" in logs, logs)
    }

    @Test
    fun `clear removes subscribed functions too`() {
        var count = 0
        EventBus.subscribe<DummyEvent> { count++ }

        EventBus.clear()
        EventBus.fire(DummyEvent())

        assertEquals(0, count)
    }
}
