package com.novaco.luxapi.cobblemon.listener

import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.pokeball.ThrownPokeballHitEvent
import com.cobblemon.mod.common.entity.pokeball.EmptyPokeBallEntity
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.server.level.ServerPlayer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class UncatchableManagerTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun registerListener() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
            UncatchableManager.register()
        }
    }

    private val player = mock<ServerPlayer>()
    private val blocked = mutableListOf<ServerPlayer>()

    @AfterEach
    fun clearCallback() {
        UncatchableManager.onCaptureBlocked = null
    }

    @Test
    fun `a boss cannot be caught by the player fighting it`() {
        assertTrue(throwBall(battling = true, "lux_is_boss").isCanceled)
        assertEquals(listOf(player), blocked)
    }

    @Test
    fun `a world boss cannot be caught in or out of battle`() {
        assertTrue(throwBall(battling = true, "lux_is_world_boss").isCanceled)
        assertTrue(throwBall(battling = false, "lux_is_world_boss").isCanceled)
    }

    @Test
    fun `an uncatchable Pokemon cannot be caught in battle`() {
        assertTrue(throwBall(battling = true, "lux_uncatchable").isCanceled)
    }

    @Test
    fun `a boss outside battle cannot be caught`() {
        assertTrue(throwBall(battling = false, "lux_is_boss").isCanceled)
    }

    @Test
    fun `an ordinary Pokemon can be caught in and out of battle`() {
        assertFalse(throwBall(battling = true).isCanceled)
        assertFalse(throwBall(battling = false).isCanceled)
        assertTrue(blocked.isEmpty())
    }

    private fun throwBall(battling: Boolean, vararg tags: String): ThrownPokeballHitEvent {
        UncatchableManager.onCaptureBlocked = { thrower, _ -> blocked.add(thrower) }
        val ball = mock<EmptyPokeBallEntity>()
        whenever(ball.owner).thenReturn(player)
        val target = mock<PokemonEntity>()
        whenever(target.tags).thenReturn(mutableSetOf(*tags))
        whenever(target.isBattling).thenReturn(battling)
        val event = ThrownPokeballHitEvent(ball, target)
        CobblemonEvents.THROWN_POKEBALL_HIT.post(event)
        return event
    }
}
