package com.novaco.luxapi.cobblemon.hooks

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.events.Cancelable
import com.cobblemon.mod.common.api.events.entity.PokemonEntityLoadEvent
import com.cobblemon.mod.common.api.events.entity.PokemonEntitySaveToWorldEvent
import com.cobblemon.mod.common.api.events.fishing.BaitSetEvent
import com.cobblemon.mod.common.api.events.pokemon.HeldItemEvent
import com.cobblemon.mod.common.api.events.pokemon.HyperTrainedIvEvent
import com.cobblemon.mod.common.api.events.pokemon.PokemonRecallEvent
import com.cobblemon.mod.common.api.events.pokemon.PokemonSentEvent
import com.cobblemon.mod.common.api.reactive.CancelableObservable
import com.cobblemon.mod.common.api.reactive.EventObservable
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.Assertions.assertAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.function.Executable
import org.mockito.Mockito
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import java.io.IOException

class SafeSubscriptionTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private class TestEvent : Cancelable()

    private val events = EventObservable<String>()
    private val cancelable = CancelableObservable<TestEvent>()

    @Test
    fun `a broken listener does not stop the later ones`() {
        val received = mutableListOf<String>()
        events.subscribeSafely { throw IllegalStateException("broken") }
        events.subscribeSafely { received.add(it) }

        assertDoesNotThrow { events.post("a") }

        assertEquals(listOf("a"), received)
    }

    @Test
    fun `a broken listener cancels a cancelable event`() {
        cancelable.subscribeSafely { throw IOException("broken") }
        val event = TestEvent()

        cancelable.post(event)

        assertTrue(event.isCanceled)
    }

    @Test
    fun `a broken listener does not cancel an event whose cancel does harm`() {
        val harmful = listOf(
            PokemonSentEvent.Pre::class.java,
            PokemonRecallEvent.Pre::class.java,
            HeldItemEvent.Pre::class.java,
            HyperTrainedIvEvent.Pre::class.java,
            BaitSetEvent::class.java,
            PokemonEntityLoadEvent::class.java,
            PokemonEntitySaveToWorldEvent::class.java
        )

        assertAll(harmful.map { type ->
            Executable {
                val observable = CancelableObservable<Cancelable>()
                val event = Mockito.mock(type)
                observable.subscribeSafely { throw IllegalStateException("broken") }

                assertDoesNotThrow(type.name) { observable.post(event) }

                verify(event, never()).cancel()
            }
        })
    }

    @Test
    fun `an error reaches the caller`() {
        events.subscribeSafely { throw NoClassDefFoundError("missing") }

        assertThrows<NoClassDefFoundError> { events.post("a") }
    }

    @Test
    fun `listeners run in priority order`() {
        val order = mutableListOf<String>()
        events.subscribeSafely(Priority.LOW) { order.add("low") }
        events.subscribeSafely { order.add("normal") }
        events.subscribeSafely(Priority.HIGHEST) { order.add("highest") }

        events.post("a")

        assertEquals(listOf("highest", "normal", "low"), order)
    }

    @Test
    fun `a listener is not called after unsubscribe`() {
        val received = mutableListOf<String>()
        val subscription = events.subscribeSafely { received.add(it) }

        events.post("a")
        subscription.unsubscribe()
        events.post("b")

        assertEquals(listOf("a"), received)
    }
}
