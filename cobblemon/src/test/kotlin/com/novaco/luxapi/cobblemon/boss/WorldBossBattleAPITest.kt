package com.novaco.luxapi.cobblemon.boss

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonNetwork
import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.pokeball.ThrownPokeballHitEvent
import com.cobblemon.mod.common.api.storage.PokemonStoreManager
import com.cobblemon.mod.common.api.storage.party.PlayerPartyStore
import com.cobblemon.mod.common.battles.BattleFormat
import com.cobblemon.mod.common.battles.BattleRegistry
import com.cobblemon.mod.common.battles.BattleSide
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor
import com.cobblemon.mod.common.entity.pokeball.EmptyPokeBallEntity
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.Pokemon
import com.novaco.luxapi.cobblemon.listener.UncatchableManager
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.server.level.ServerPlayer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mockConstruction
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.util.UUID

@Suppress("DEPRECATION")
class WorldBossBattleAPITest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val originalStorage = Cobblemon.storage
    private val player = mock<ServerPlayer>()
    private val battle = mock<PokemonBattle>()
    private val statuses = mutableListOf<BossJoinStatus>()

    @BeforeEach
    fun setUpBattle() {
        val party = mock<PlayerPartyStore>()
        whenever(party.iterator()).thenReturn(mutableListOf<Pokemon>().iterator())
        val storage = mock<PokemonStoreManager>()
        whenever(storage.getParty(player)).thenReturn(party)
        Cobblemon.storage = storage

        val side1 = BattleSide().also { it.battle = battle }
        val side2 = BattleSide().also { it.battle = battle }
        val battleId = UUID.randomUUID()
        whenever(player.uuid).thenReturn(UUID.randomUUID())
        whenever(battle.battleId).thenReturn(battleId)
        whenever(battle.format).thenReturn(BattleFormat.GEN_9_SINGLES)
        whenever(battle.side1).thenReturn(side1)
        whenever(battle.side2).thenReturn(side2)
        whenever(battle.sides).thenReturn(listOf(side1, side2))
    }

    @AfterEach
    fun restoreStorage() {
        Cobblemon.storage = originalStorage
    }

    @Test
    fun `joining a running battle reports an error and opens no battle screen`() {
        whenever(battle.actors).thenReturn(emptyList())

        mockStatic(BattleRegistry::class.java).use { registry ->
            registry.`when`<PokemonBattle?> { BattleRegistry.getBattle(battle.battleId) }.thenReturn(battle)
            mockConstruction(PlayerBattleActor::class.java).use {
                mockStatic(CobblemonNetwork::class.java).use { network ->
                    WorldBossBattleAPI.joinOngoingBattle(player, battle) { _, status -> statuses.add(status) }

                    assertEquals(listOf(BossJoinStatus.ERROR), statuses)
                    network.verifyNoInteractions()
                }
            }
        }
    }

    @Test
    fun `a player already in the battle is told so`() {
        val actor = mock<BattleActor>()
        whenever(actor.isForPlayer(player)).thenReturn(true)
        whenever(battle.actors).thenReturn(listOf(actor))

        WorldBossBattleAPI.joinOngoingBattle(player, battle) { _, status -> statuses.add(status) }

        assertEquals(listOf(BossJoinStatus.ALREADY_IN_BATTLE), statuses)
    }

    @Test
    fun `the battle hook still runs when catching is blocked by default`() {
        UncatchableManager.register()
        WorldBossBattleAPI.register()
        val ball = mock<EmptyPokeBallEntity>()
        whenever(ball.owner).thenReturn(player)
        val boss = mock<PokemonEntity>()
        val battleId = battle.battleId
        whenever(boss.tags).thenReturn(mutableSetOf("lux_is_boss"))
        whenever(boss.isBattling).thenReturn(true)
        whenever(boss.battleId).thenReturn(battleId)
        val hooked = mutableListOf<PokemonEntity>()
        val event = ThrownPokeballHitEvent(ball, boss)

        mockStatic(BattleRegistry::class.java).use { registry ->
            registry.`when`<PokemonBattle?> { BattleRegistry.getBattle(battleId) }.thenReturn(battle)
            WorldBossBattleAPI.onPlayerJoinBossBattle = { _, _, target -> hooked.add(target); false }
            try {
                CobblemonEvents.THROWN_POKEBALL_HIT.post(event)
            } finally {
                WorldBossBattleAPI.onPlayerJoinBossBattle = null
            }
        }

        assertEquals(listOf(boss), hooked)
        assertTrue(event.isCanceled)
    }
}
