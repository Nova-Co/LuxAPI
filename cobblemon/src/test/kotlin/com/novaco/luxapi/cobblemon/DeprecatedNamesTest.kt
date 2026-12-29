package com.novaco.luxapi.cobblemon

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.storage.PokemonStoreManager
import com.cobblemon.mod.common.api.storage.pc.PCStore
import com.cobblemon.mod.common.pokemon.IVs
import com.cobblemon.mod.common.pokemon.Pokemon
import com.novaco.luxapi.cobblemon.ai.event.LuxAIEvent
import com.novaco.luxapi.cobblemon.ai.event.LuxAIEventListener
import com.novaco.luxapi.cobblemon.ai.event.LuxAIEvents
import com.novaco.luxapi.cobblemon.boss.BossBallHandler
import com.novaco.luxapi.cobblemon.boss.WorldBossBattleAPI
import com.novaco.luxapi.cobblemon.boss.reward.BossRewardManager
import com.novaco.luxapi.cobblemon.data.PokemonPersistenceBridge
import com.novaco.luxapi.cobblemon.evolution.EvolutionHook
import com.novaco.luxapi.cobblemon.fx.BossFxWrapper
import com.novaco.luxapi.cobblemon.fx.MoLangCinematicAPI
import com.novaco.luxapi.cobblemon.fx.MoLangTimelines
import com.novaco.luxapi.cobblemon.fx.PokemonEffects
import com.novaco.luxapi.cobblemon.npc.battle.BattleRegistry
import com.novaco.luxapi.cobblemon.npc.battle.NpcBattleCallbacks
import com.novaco.luxapi.cobblemon.pokemon.isPerfect
import com.novaco.luxapi.cobblemon.storage.PCStorageManager
import com.novaco.luxapi.cobblemon.storage.getLegendariesInPC
import com.novaco.luxapi.cobblemon.storage.getPCAverageIVs
import com.novaco.luxapi.cobblemon.tag.SpeciesLabelManager
import com.novaco.luxapi.cobblemon.tag.TagManager
import com.novaco.luxapi.commons.player.LuxPlayer
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.schedule.Activity
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.util.UUID

/**
 * Checks that the old names, which leave in 2.0, still work.
 */
@Suppress("DEPRECATION")
class DeprecatedNamesTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    @Test
    fun `the old object names point to the new objects`() {
        assertSame(LuxAIEvents, LuxAIEventListener)
        assertSame(NpcBattleCallbacks, BattleRegistry)
        assertSame(SpeciesLabelManager, TagManager)
        assertSame(PokemonEffects, BossFxWrapper)
        assertSame(MoLangTimelines, MoLangCinematicAPI)
        assertSame(BossBallHandler, WorldBossBattleAPI)
    }

    @Test
    fun `listeners added with the old names receive events`() {
        val entity = mock<LivingEntity>()
        val received = mutableListOf<LuxAIEvent>()
        LuxAIEventListener.subscribeToActivity { if (it.entity === entity) received.add(it) }
        LuxAIEventListener.subscribeToTarget { if (it.entity === entity) received.add(it) }

        LuxAIEvents.postActivityChange(entity, null, Activity.IDLE)
        LuxAIEvents.postTargetAcquired(entity, mock())

        assertEquals(2, received.size)
    }

    @Test
    fun `an evolution hook gives its species under both names`() {
        val hook = object : EvolutionHook("pikachu") {
            override fun checkConditions(pokemon: Pokemon, player: ServerPlayer): Boolean = true
        }

        assertEquals("pikachu", hook.sourceSpecies)
        assertEquals("pikachu", hook.targetSpecies)
    }

    @Test
    fun `the old PC and Pokemon helpers still answer`() {
        val serverPlayer = mock<ServerPlayer>()
        val pc = mock<PCStore>()
        val storage = mock<PokemonStoreManager>()
        val player = mock<LuxPlayer>()
        val pokemon = mock<Pokemon>()
        whenever(pc.iterator()).thenAnswer { mutableListOf<Pokemon>().iterator() }
        whenever(storage.getPC(serverPlayer)).thenReturn(pc)
        whenever(player.handle).thenReturn(serverPlayer)
        whenever(pokemon.ivs).thenReturn(IVs())
        val original = Cobblemon.storage
        Cobblemon.storage = storage
        try {
            assertEquals(0.0, PCStorageManager.getStats(player))
            assertEquals(0.0, player.getPCAverageIVs())
            assertEquals(emptyList<Pokemon>(), player.getLegendariesInPC())
            assertFalse(pokemon.isPerfect())
        } finally {
            Cobblemon.storage = original
        }
    }

    @Test
    fun `the old save and load names report a missing storage`() {
        val id = UUID.randomUUID()

        assertFalse(PokemonPersistenceBridge.saveToDatabaseAsync(id, id, mock()).join())
        assertNull(PokemonPersistenceBridge.loadFromDatabaseAsync(id, id).join())
    }

    @Test
    fun `AI listeners stop after unsubscribe`() {
        val entity = mock<LivingEntity>()
        val received = mutableListOf<LuxAIEvent>()
        val subscriptions = listOf(
            LuxAIEvents.onActivityChanged { if (it.entity === entity) received.add(it) },
            LuxAIEvents.onTargetAcquired { if (it.entity === entity) received.add(it) }
        )

        LuxAIEvents.postActivityChange(entity, null, Activity.IDLE)
        LuxAIEvents.postTargetAcquired(entity, mock())
        subscriptions.forEach { it.unsubscribe() }
        LuxAIEvents.postActivityChange(entity, null, Activity.IDLE)
        LuxAIEvents.postTargetAcquired(entity, mock())

        assertEquals(2, received.size)
    }

    @Test
    fun `cancelled is another name for isCanceled`() {
        val event = BossRewardManager.RewardDistributionEvent("pool", null, emptyList())

        event.cancelled = true
        assertTrue(event.isCanceled)

        event.isCanceled = false
        assertFalse(event.cancelled)
    }
}
