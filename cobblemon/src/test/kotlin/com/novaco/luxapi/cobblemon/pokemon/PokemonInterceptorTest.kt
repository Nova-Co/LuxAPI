package com.novaco.luxapi.cobblemon.pokemon

import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.pokemon.EvGainedEvent
import com.cobblemon.mod.common.api.events.pokemon.ExperienceGainedEvent
import com.cobblemon.mod.common.api.events.pokemon.HeldItemEvent
import com.cobblemon.mod.common.api.events.pokemon.PokemonSentEvent
import com.cobblemon.mod.common.api.events.pokemon.ShinyChanceCalculationEvent
import com.cobblemon.mod.common.api.events.storage.ReleasePokemonEvent
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock

class PokemonInterceptorTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    @Test
    fun `onShinyChance delivers the event until unsubscribed`() {
        val event = mock<ShinyChanceCalculationEvent>()
        val received = mutableListOf<ShinyChanceCalculationEvent>()
        val subscription = PokemonInterceptor.onShinyChance { received.add(it) }

        CobblemonEvents.SHINY_CHANCE_CALCULATION.post(event)
        subscription.unsubscribe()
        CobblemonEvents.SHINY_CHANCE_CALCULATION.post(event)

        assertEquals(listOf(event), received)
    }

    @Test
    fun `onExperienceGain delivers the event until unsubscribed`() {
        val event = mock<ExperienceGainedEvent.Pre>()
        val received = mutableListOf<ExperienceGainedEvent.Pre>()
        val subscription = PokemonInterceptor.onExperienceGain { received.add(it) }

        CobblemonEvents.EXPERIENCE_GAINED_EVENT_PRE.post(event)
        subscription.unsubscribe()
        CobblemonEvents.EXPERIENCE_GAINED_EVENT_PRE.post(event)

        assertEquals(listOf(event), received)
    }

    @Test
    fun `onEvGain delivers the event until unsubscribed`() {
        val event = mock<EvGainedEvent.Pre>()
        val received = mutableListOf<EvGainedEvent.Pre>()
        val subscription = PokemonInterceptor.onEvGain { received.add(it) }

        CobblemonEvents.EV_GAINED_EVENT_PRE.post(event)
        subscription.unsubscribe()
        CobblemonEvents.EV_GAINED_EVENT_PRE.post(event)

        assertEquals(listOf(event), received)
    }

    @Test
    fun `onRelease delivers the event until unsubscribed`() {
        val event = mock<ReleasePokemonEvent.Pre>()
        val received = mutableListOf<ReleasePokemonEvent.Pre>()
        val subscription = PokemonInterceptor.onRelease { received.add(it) }

        CobblemonEvents.POKEMON_RELEASED_EVENT_PRE.post(event)
        subscription.unsubscribe()
        CobblemonEvents.POKEMON_RELEASED_EVENT_PRE.post(event)

        assertEquals(listOf(event), received)
    }

    @Test
    fun `onSendOut delivers the event until unsubscribed`() {
        val event = mock<PokemonSentEvent.Pre>()
        val received = mutableListOf<PokemonSentEvent.Pre>()
        val subscription = PokemonInterceptor.onSendOut { received.add(it) }

        CobblemonEvents.POKEMON_SENT_PRE.post(event)
        subscription.unsubscribe()
        CobblemonEvents.POKEMON_SENT_PRE.post(event)

        assertEquals(listOf(event), received)
    }

    @Test
    fun `onHeldItemChange delivers the event until unsubscribed`() {
        val event = mock<HeldItemEvent.Pre>()
        val received = mutableListOf<HeldItemEvent.Pre>()
        val subscription = PokemonInterceptor.onHeldItemChange { received.add(it) }

        CobblemonEvents.HELD_ITEM_PRE.post(event)
        subscription.unsubscribe()
        CobblemonEvents.HELD_ITEM_PRE.post(event)

        assertEquals(listOf(event), received)
    }
}
