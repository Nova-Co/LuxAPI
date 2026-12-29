package com.novaco.luxapi.cobblemon.hooks

import com.cobblemon.mod.common.api.events.drops.LootDroppedEvent
import com.cobblemon.mod.common.api.events.entity.SpawnEvent
import com.cobblemon.mod.common.api.events.fishing.BobberSpawnPokemonEvent
import com.cobblemon.mod.common.api.events.fishing.PokerodCastEvent
import com.cobblemon.mod.common.api.events.pokemon.RidePokemonEvent
import com.cobblemon.mod.common.api.events.pokemon.TradeEvent
import com.cobblemon.mod.common.api.events.starter.StarterChosenEvent
import com.cobblemon.mod.common.api.spawning.detail.SpawnAction
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.novaco.luxapi.cobblemon.drop.DropInterceptEvent
import com.novaco.luxapi.cobblemon.fishing.FishingCastInterceptEvent
import com.novaco.luxapi.cobblemon.fishing.FishingSpawnInterceptEvent
import com.novaco.luxapi.cobblemon.riding.RideAttemptEvent
import com.novaco.luxapi.cobblemon.spawning.SpawnInterceptEvent
import com.novaco.luxapi.cobblemon.starter.StarterChosenInterceptEvent
import com.novaco.luxapi.cobblemon.trade.TradeInterceptEvent
import net.minecraft.SharedConstants
import net.minecraft.core.BlockPos
import net.minecraft.server.Bootstrap
import net.minecraft.world.item.ItemStack
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.Mockito.CALLS_REAL_METHODS
import org.mockito.kotlin.mock
import java.util.UUID

class CancelStateTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private inline fun <reified T : Any> source(): T = mock(defaultAnswer = CALLS_REAL_METHODS)

    private fun assertFollowsCancel(isCanceled: () -> Boolean, cancel: () -> Unit) {
        assertFalse(isCanceled())
        cancel()
        assertTrue(isCanceled())
    }

    @Test
    fun `a drop shows whether it is canceled`() {
        val event = DropInterceptEvent(mock(), null, null, mutableListOf(), source<LootDroppedEvent>())
        assertFollowsCancel(event::isCanceled, event::cancel)
    }

    @Test
    fun `a rod cast shows whether it is canceled`() {
        val event = FishingCastInterceptEvent(ItemStack.EMPTY, ItemStack.EMPTY, mock(), source<PokerodCastEvent.Pre>())
        assertFollowsCancel(event::isCanceled, event::cancel)
    }

    @Test
    fun `a bobber spawn shows whether it is canceled`() {
        val event = FishingSpawnInterceptEvent(
            mock(), ItemStack.EMPTY, mock<SpawnAction<*>>(), source<BobberSpawnPokemonEvent.Pre>()
        )
        assertFollowsCancel(event::isCanceled, event::cancel)
    }

    @Test
    fun `a ride attempt shows whether it is canceled`() {
        val event = RideAttemptEvent(mock(), mock(), source<RidePokemonEvent.Pre>())
        assertFollowsCancel(event::isCanceled, event::cancel)
    }

    @Test
    fun `a spawn shows whether it is canceled`() {
        val event = SpawnInterceptEvent(mock(), mock(), BlockPos.ZERO, "Mewtwo", source<SpawnEvent<PokemonEntity>>())
        assertFollowsCancel(event::isCanceled, event::cancel)
    }

    @Test
    fun `a starter choice shows whether it is canceled`() {
        val event = StarterChosenInterceptEvent(mock(), mock(), source<StarterChosenEvent>())
        assertFollowsCancel(event::isCanceled, event::cancel)
    }

    @Test
    fun `a trade shows whether it is canceled`() {
        val event = TradeInterceptEvent(UUID.randomUUID(), mock(), UUID.randomUUID(), mock(), source<TradeEvent.Pre>())
        assertFollowsCancel(event::isCanceled, event::cancel)
    }
}
