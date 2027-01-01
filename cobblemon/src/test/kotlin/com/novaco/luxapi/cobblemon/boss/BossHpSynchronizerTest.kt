package com.novaco.luxapi.cobblemon.boss

import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.entity.PokemonEntityLoadEvent
import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.Pokemon
import com.novaco.luxapi.cobblemon.boss.aggro.BossAggroManager
import com.novaco.luxapi.cobblemon.boss.minion.BossMinionManager
import com.novaco.luxapi.cobblemon.boss.phase.BossPhase
import com.novaco.luxapi.cobblemon.boss.phase.BossPhaseManager
import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.scheduler.LuxScheduler
import com.novaco.luxapi.core.bossbar.BossBarManager
import com.novaco.luxapi.core.scoreboard.ScoreboardManager
import net.minecraft.SharedConstants
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.server.Bootstrap
import net.minecraft.server.level.ServerBossEvent
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.Level
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mockConstruction
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.UUID

class BossHpSynchronizerTest {

    companion object {
        private const val MAX_HP = 100

        @JvmStatic
        @BeforeAll
        fun bootstrap() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
            BossHpSynchronizer.register()
        }
    }

    /** A boss whose Pokemon and entity keep the health that is written to them. */
    private class FakeBoss(val uuid: UUID, vararg tags: String, clientSide: Boolean = false) {
        var hp = MAX_HP
        var health = 20f
        var maxHealth = 20f
        val entity = mock<PokemonEntity>()

        init {
            val pokemon = mock<Pokemon>()
            whenever(pokemon.maxHealth).thenReturn(MAX_HP)
            whenever(pokemon.currentHealth).thenAnswer { hp }
            doAnswer { hp = it.getArgument(0); null }.whenever(pokemon).currentHealth = any()
            val level = if (clientSide) mock<Level>() else mock<ServerLevel>()
            whenever(entity.uuid).thenReturn(uuid)
            whenever(entity.pokemon).thenReturn(pokemon)
            Entity::class.java.getDeclaredField("level").apply { isAccessible = true }.set(entity, level)
            whenever(entity.tags).thenReturn(mutableSetOf(*tags))
            whenever(entity.health).thenAnswer { health }
            doAnswer { health = it.getArgument(0); null }.whenever(entity).health = any()
            whenever(entity.maxHealth).thenAnswer { maxHealth }
            whenever(entity.isAlive).thenAnswer { health > 0f }
        }

        fun remove(reason: Entity.RemovalReason) {
            whenever(entity.isAlive).thenReturn(false)
            whenever(entity.isRemoved).thenReturn(true)
            whenever(entity.removalReason).thenReturn(reason)
        }
    }

    private val bossUuid = UUID.randomUUID()
    private val boss = FakeBoss(bossUuid)
    private val raidBoard = "raid_$bossUuid"
    private val previousScheduler = LuxAPI.schedulerProvider
    private var phasesRun = 0

    @BeforeEach
    fun bindBoss() {
        val scheduler = mock<LuxScheduler>()
        whenever(scheduler.runRepeating(any(), any(), any())).thenReturn(mock())
        LuxAPI.schedulerProvider = { scheduler }
        BossPhaseManager.registerPhases(bossUuid, listOf(BossPhase(0.5f, { phasesRun++ })))
        BossHpSynchronizer.bindToBossBar(boss.entity)
        BossHpSynchronizer.tick()
    }

    @AfterEach
    fun forgetBoss() {
        BossHpSynchronizer.unbind(bossUuid)
        BossPhaseManager.unregister(bossUuid)
        BossBarManager.unregister(bossUuid)
        ScoreboardManager.destroyScoreboard(raidBoard) { null }
        BossMinionManager.clearMinions(bossUuid)
        BossAggroManager.clearAggro(bossUuid)
        LuxAPI.schedulerProvider = previousScheduler
    }

    private fun load(boss: FakeBoss) {
        CobblemonEvents.POKEMON_ENTITY_LOAD.post(PokemonEntityLoadEvent(boss.entity, CompoundTag()))
    }

    @Test
    fun `despawned boss no longer has phases`() {
        boss.remove(Entity.RemovalReason.DISCARDED)
        BossHpSynchronizer.tick()

        BossPhaseManager.evaluatePhases(boss.entity, 0f)

        assertEquals(0, phasesRun)
    }

    /** Gives the boss a minion, a raid scoreboard and a player who hit it, and returns the minion. */
    private fun startRaid(): PokemonEntity {
        whenever(boss.entity.server).thenReturn(mock())
        ScoreboardManager.getOrCreateScoreboard(raidBoard, Component.literal("Raid"))
        whenever((boss.entity.level() as ServerLevel).addFreshEntity(any())).thenReturn(true)
        val minionPokemon = mock<Pokemon>()
        val minion = mockConstruction(PokemonProperties::class.java) { properties, _ ->
            whenever(properties.create(anyOrNull())).thenReturn(minionPokemon)
        }.use {
            mockConstruction(PokemonEntity::class.java) { entity, _ ->
                val pokemon = mock<Pokemon>()
                whenever(pokemon.entity).thenReturn(entity)
                whenever(entity.pokemon).thenReturn(pokemon)
                whenever(entity.isAlive).thenReturn(true)
            }.use { minions ->
                BossMinionManager.summonMinions(boss.entity, "zubat", 1)
                minions.constructed().single()
            }
        }
        val attacker = mock<ServerPlayer>()
        whenever(attacker.uuid).thenReturn(UUID.randomUUID())
        BossAggroManager.addDamage(boss.entity, attacker, 10.0)
        return minion
    }

    @Test
    fun `despawned boss takes its scoreboard, minions and damage ranking with it`() {
        val minion = startRaid()
        boss.remove(Entity.RemovalReason.DISCARDED)

        BossHpSynchronizer.tick()

        assertNull(ScoreboardManager.getScoreboard(raidBoard))
        verify(minion).discard()
        assertEquals(emptyList<Any>(), BossAggroManager.getTopDamagers(boss.entity))
    }

    @Test
    fun `boss in an unloaded chunk keeps its scoreboard, minions and damage ranking`() {
        val minion = startRaid()
        boss.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK)

        BossHpSynchronizer.tick()

        assertNotNull(ScoreboardManager.getScoreboard(raidBoard))
        verify(minion, never()).discard()
        assertEquals(1, BossAggroManager.getTopDamagers(boss.entity).size)
    }

    @Test
    fun `dying boss keeps its damage ranking for the defeat`() {
        startRaid()
        boss.health = 0f

        BossHpSynchronizer.tick()

        assertEquals(1, BossAggroManager.getTopDamagers(boss.entity).size)
    }

    @Test
    fun `dying boss no longer has phases`() {
        boss.health = 0f
        BossHpSynchronizer.tick()

        BossPhaseManager.evaluatePhases(boss.entity, 0f)

        assertEquals(0, phasesRun)
    }

    @Test
    fun `boss in an unloaded chunk keeps its phases`() {
        boss.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK)
        BossHpSynchronizer.tick()

        BossPhaseManager.evaluatePhases(boss.entity, 0f)

        assertEquals(1, phasesRun)
    }

    @Test
    fun `overworld damage lowers the battle health and runs the phases`() {
        boss.health = 15f
        BossHpSynchronizer.tick()
        assertEquals(75, boss.hp)
        assertEquals(15f, boss.health)
        assertEquals(0, phasesRun)

        boss.health = 10f
        BossHpSynchronizer.tick()

        assertEquals(50, boss.hp)
        assertEquals(1, phasesRun)
    }

    @Test
    fun `overworld damage is kept when Cobblemon rounds the entity health up`() {
        boss.health = 19.5f
        BossHpSynchronizer.tick()
        boss.health = 20f
        BossHpSynchronizer.tick()

        boss.health -= 0.5f
        BossHpSynchronizer.tick()

        assertEquals(95, boss.hp, "two hits of 0.5 out of 20")
    }

    @Test
    fun `hits smaller than one battle health add up`() {
        boss.maxHealth = 1000f
        BossHpSynchronizer.tick()

        repeat(4) {
            boss.health -= 4f
            BossHpSynchronizer.tick()
        }

        assertEquals(99, boss.hp, "16 of 1000 is 1.6 of 100, rounded in favour of the boss")
    }

    @Test
    fun `overworld damage never knocks the Pokemon out by itself`() {
        boss.health = 0.01f
        BossHpSynchronizer.tick()

        assertEquals(1, boss.hp)
    }

    @Test
    fun `overworld damage does not revive a fainted Pokemon`() {
        boss.hp = 0
        BossHpSynchronizer.bindToBossBar(boss.entity)
        boss.health = 15f

        BossHpSynchronizer.tick()

        assertEquals(0, boss.hp)
    }

    @Test
    fun `battle damage sets the entity health`() {
        boss.hp = 40
        BossHpSynchronizer.tick()

        assertEquals(8f, boss.health)
        assertEquals(1, phasesRun)
    }

    @Test
    fun `during a battle only the battle decides the health`() {
        whenever(boss.entity.battleId).thenReturn(UUID.randomUUID())
        boss.health = 10f
        BossHpSynchronizer.tick()

        assertEquals(MAX_HP, boss.hp)
        assertEquals(20f, boss.health)
    }

    @Test
    fun `changing the maximum health is not damage`() {
        boss.maxHealth = 40f
        BossHpSynchronizer.tick()
        assertEquals(MAX_HP, boss.hp)
        assertEquals(40f, boss.health)

        boss.maxHealth = 10f
        boss.health = 10f
        BossHpSynchronizer.tick()

        assertEquals(MAX_HP, boss.hp)
    }

    @Test
    fun `boss that is loaded again continues its phases`() {
        boss.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK)
        BossHpSynchronizer.tick()
        val reloaded = FakeBoss(bossUuid)

        load(reloaded)
        reloaded.hp = 40
        BossHpSynchronizer.tick()
        BossHpSynchronizer.tick()

        assertEquals(1, phasesRun)
    }

    @Test
    fun `boss that changes the world is still followed after the old entity is gone`() {
        val moved = FakeBoss(bossUuid)
        load(moved)
        boss.remove(Entity.RemovalReason.CHANGED_DIMENSION)
        BossHpSynchronizer.tick()

        moved.hp = 40
        BossHpSynchronizer.tick()

        assertEquals(1, phasesRun)
    }

    @Test
    fun `boss with a boss bar gets it back when it is loaded`() {
        val uuid = UUID.randomUUID()
        mockConstruction(ServerBossEvent::class.java) { _, context ->
            assertEquals("Raid: Boss", (context.arguments()[0] as Component).string)
        }.use { bars ->
            load(FakeBoss(uuid, "lux_is_boss", "lux_boss_bar:Raid: Boss"))
            BossBarManager.updateProgress(uuid, 0.5f)

            verify(bars.constructed().single()).progress = 0.5f
        }
        BossBarManager.unregister(uuid)
        BossHpSynchronizer.unbind(uuid)
    }

    @Test
    fun `Pokemon that is not a boss is left alone when it is loaded`() {
        val wild = FakeBoss(UUID.randomUUID())
        load(wild)
        wild.health = 10f

        BossHpSynchronizer.tick()

        assertEquals(MAX_HP, wild.hp)
        assertEquals(10f, wild.health)
    }

    @Test
    fun `entity loaded on the client does not replace the boss`() {
        load(FakeBoss(bossUuid, "lux_is_boss", clientSide = true))

        boss.hp = 40
        BossHpSynchronizer.tick()

        assertEquals(1, phasesRun)
    }

    @Test
    fun `phase can start more bosses`() {
        val added = List(20) { FakeBoss(UUID.randomUUID()) }
        BossPhaseManager.registerPhases(
            bossUuid,
            listOf(BossPhase(0.5f, { added.forEach { BossHpSynchronizer.bindToBossBar(it.entity) } }))
        )
        BossHpSynchronizer.bindToBossBar(FakeBoss(UUID.randomUUID()).also { it.hp = 40 }.entity)
        boss.hp = 40

        BossHpSynchronizer.tick()
        BossHpSynchronizer.tick()
        added.forEach { it.hp = 50 }
        BossHpSynchronizer.tick()

        assertTrue(added.all { it.health == 10f })
        added.forEach { BossHpSynchronizer.unbind(it.uuid) }
    }
}
