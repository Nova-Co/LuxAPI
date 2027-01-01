package com.novaco.luxapi.cobblemon.pokemon

import com.cobblemon.mod.common.api.pokemon.stats.Stat
import com.cobblemon.mod.common.api.pokemon.stats.Stats
import com.cobblemon.mod.common.pokemon.IVs
import net.minecraft.nbt.NbtOps
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.Pokemon
import com.novaco.luxapi.cobblemon.boss.BossHpSynchronizer
import com.novaco.luxapi.cobblemon.boss.event.BossHooks
import com.novaco.luxapi.cobblemon.boss.phase.BossPhaseManager
import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.scheduler.LuxScheduler
import com.novaco.luxapi.core.bossbar.BossBarManager
import net.minecraft.SharedConstants
import net.minecraft.network.chat.Component
import net.minecraft.server.Bootstrap
import net.minecraft.server.level.ServerBossEvent
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.ai.attributes.AttributeInstance
import net.minecraft.world.entity.ai.attributes.Attributes
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mockConstruction
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.UUID

class WildPokemonBuilderTest {

    companion object {
        private const val COBBLEMON_MAX_HEALTH = 37.0

        private val spawned = mutableListOf<PokemonEntity>()

        @JvmStatic
        @BeforeAll
        fun bootstrap() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
            BossHooks.onBossSpawned { spawned.add(it.bossEntity) }
        }
    }

    private val level = mock<ServerLevel>()
    private val entity = mock<PokemonEntity>()
    private val uuid = UUID.randomUUID()
    private val previousScheduler = LuxAPI.schedulerProvider

    @BeforeEach
    fun setUp() {
        spawned.clear()
        val scheduler = mock<LuxScheduler>()
        whenever(scheduler.runRepeating(any(), any(), any())).thenReturn(mock())
        LuxAPI.schedulerProvider = { scheduler }
        val pokemon = mock<Pokemon>()
        whenever(pokemon.entity).thenReturn(entity)
        whenever(entity.pokemon).thenReturn(pokemon)
        whenever(entity.uuid).thenReturn(uuid)
    }

    @AfterEach
    fun tearDown() {
        BossBarManager.unregister(uuid)
        BossPhaseManager.unregister(uuid)
        BossHpSynchronizer.unbind(uuid)
        LuxAPI.schedulerProvider = previousScheduler
    }

    private fun worldAccepts(accepted: Boolean) {
        whenever(level.addFreshEntity(entity)).thenReturn(accepted)
    }

    @Test
    fun `color codes in the custom name become colors`() {
        worldAccepts(true)

        WildPokemonBuilder("pikachu").customName("&6Big One").configureAndAdd(level, entity)

        verify(entity).customName = Component.literal("§6Big One")
    }

    @Test
    fun `blocked spawn returns null and starts no boss`() {
        worldAccepts(false)
        var phases = 0

        mockConstruction(ServerBossEvent::class.java).use { bars ->
            val result = WildPokemonBuilder("pikachu")
                .bossBar("Boss")
                .addPhase(0.5f) { phases++ }
                .configureAndAdd(level, entity)
            BossBarManager.updateProgress(uuid, 0.5f)
            BossPhaseManager.evaluatePhases(entity, 0f)

            assertNull(result)
            assertEquals(0, phases)
            assertTrue(spawned.isEmpty())
            bars.constructed().forEach { verify(it, never()).progress = 0.5f }
        }
    }

    @Test
    fun `spawned boss gets its bar, phases and event`() {
        worldAccepts(true)
        var phases = 0

        mockConstruction(ServerBossEvent::class.java).use { bars ->
            val result = WildPokemonBuilder("pikachu")
                .bossBar("Boss")
                .addPhase(0.5f) { phases++ }
                .configureAndAdd(level, entity)
            BossBarManager.updateProgress(uuid, 0.5f)
            BossPhaseManager.evaluatePhases(entity, 0f)

            assertSame(entity, result)
            assertEquals(1, phases)
            assertEquals(listOf(entity), spawned)
            verify(bars.constructed().single()).progress = 0.5f
        }
    }

    @Test
    fun `bosses from one builder each run their own phases`() {
        worldAccepts(true)
        val second = mock<PokemonEntity>()
        val secondUuid = UUID.randomUUID()
        val secondPokemon = mock<Pokemon>()
        whenever(secondPokemon.entity).thenReturn(second)
        whenever(second.pokemon).thenReturn(secondPokemon)
        whenever(second.uuid).thenReturn(secondUuid)
        whenever(level.addFreshEntity(second)).thenReturn(true)
        val changed = mutableListOf<UUID>()
        val builder = WildPokemonBuilder("pikachu").addPhase(0.5f) { changed.add(it.uuid) }

        builder.configureAndAdd(level, entity)
        BossPhaseManager.evaluatePhases(entity, 0f)
        builder.configureAndAdd(level, second)
        BossPhaseManager.evaluatePhases(second, 0f)

        assertEquals(listOf(uuid, secondUuid), changed)
        BossPhaseManager.unregister(secondUuid)
        BossHpSynchronizer.unbind(secondUuid)
    }

    @Test
    fun `phases run on the server tick without a boss bar`() {
        worldAccepts(true)
        val pokemon = entity.pokemon
        whenever(pokemon.maxHealth).thenReturn(100)
        whenever(pokemon.currentHealth).thenReturn(40)
        whenever(entity.isAlive).thenReturn(true)
        var phases = 0

        WildPokemonBuilder("pikachu").addPhase(0.5f) { phases++ }.configureAndAdd(level, entity)
        BossHpSynchronizer.tick()

        assertEquals(1, phases)
    }

    @Test
    fun `boss bar name is stored on the entity`() {
        worldAccepts(true)

        mockConstruction(ServerBossEvent::class.java).use {
            WildPokemonBuilder("pikachu").bossBar("Raid Boss").configureAndAdd(level, entity)
        }

        verify(entity).addTag("lux_boss_bar:Raid Boss")
    }

    private fun maxHealthAfter(hp: Double): AttributeInstance {
        worldAccepts(true)
        val attribute = AttributeInstance(Attributes.MAX_HEALTH) {}.apply { baseValue = COBBLEMON_MAX_HEALTH }
        whenever(entity.getAttribute(Attributes.MAX_HEALTH)).thenReturn(attribute)
        whenever(entity.maxHealth).thenAnswer { attribute.value.toFloat() }
        WildPokemonBuilder("pikachu").customMaxHealth(hp).configureAndAdd(level, entity)
        return attribute
    }

    @Test
    fun `custom maximum health stays when Cobblemon sets its own`() {
        val attribute = maxHealthAfter(500.0)

        attribute.baseValue = COBBLEMON_MAX_HEALTH

        assertEquals(500.0, attribute.value)
        verify(entity).health = 500f
    }

    @Test
    fun `custom maximum health can be lower than that of Cobblemon`() {
        val attribute = maxHealthAfter(10.0)

        attribute.baseValue = COBBLEMON_MAX_HEALTH

        assertEquals(10.0, attribute.value)
    }

    @Test
    fun `custom maximum health is saved with the entity`() {
        val saved = maxHealthAfter(500.0).save()
        val loaded = AttributeInstance(Attributes.MAX_HEALTH) {}.apply { load(saved) }

        loaded.baseValue = COBBLEMON_MAX_HEALTH

        assertEquals(500.0, loaded.value)
    }

    @Test
    fun `health starts within the limits of Minecraft`() {
        maxHealthAfter(5000.0)
        maxHealthAfter(0.0)

        verify(entity).health = 1024f
        verify(entity).health = 1f
    }

    @Test
    fun `disableExp stops the entity from dropping experience`() {
        worldAccepts(true)

        WildPokemonBuilder("pikachu").disableExp().configureAndAdd(level, entity)

        verify(entity).skipDropExperience()
    }

    private fun ivsFrom(builder: WildPokemonBuilder): IVs {
        val ivs = IVs()
        val target = mock<Pokemon>()
        whenever(target.setIV(any(), any())).thenAnswer { ivs[it.getArgument<Stat>(0)] = it.getArgument<Int>(1) }
        builder.applyStats(target)
        return ivs
    }

    @Test
    fun `flawless IVs can be saved`() {
        val ivs = ivsFrom(WildPokemonBuilder("pikachu").flawless())

        assertEquals(Stats.PERMANENT.associateWith { 31 }, ivs.associate { it.key to it.value })
        assertTrue(IVs.CODEC.encodeStart(NbtOps.INSTANCE, ivs).isSuccess)
    }

    @Test
    fun `random IVs can be saved`() {
        val ivs = ivsFrom(WildPokemonBuilder("pikachu").randomizeIVs(5, 10))

        assertEquals(Stats.PERMANENT, ivs.map { it.key }.toSet())
        assertTrue(ivs.all { it.value in 5..10 })
        assertTrue(IVs.CODEC.encodeStart(NbtOps.INSTANCE, ivs).isSuccess)
    }

    @Test
    fun `a Pokemon that is not a boss fires no boss spawn event`() {
        worldAccepts(true)

        WildPokemonBuilder("pikachu").glowing().configureAndAdd(level, entity)

        assertTrue(spawned.isEmpty())
    }

    @Test
    fun `a Pokemon tagged as a boss fires the boss spawn event`() {
        worldAccepts(true)

        WildPokemonBuilder("pikachu").addTag("lux_is_world_boss").configureAndAdd(level, entity)

        assertEquals(listOf(entity), spawned)
    }
}
