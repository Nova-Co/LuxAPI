package com.novaco.luxapi.cobblemon.boss.minion

import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.Pokemon
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.Entity
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mockConstruction
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.util.UUID

class BossMinionManagerTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrap() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val level = mock<ServerLevel>()
    private val boss = mock<PokemonEntity>()
    private val bossId = UUID.randomUUID()
    private val minion = mock<Pokemon>()

    @BeforeEach
    fun setUp() {
        whenever(boss.uuid).thenReturn(bossId)
        Entity::class.java.getDeclaredField("level").apply { isAccessible = true }.set(boss, level)
    }

    @AfterEach
    fun tearDown() = BossMinionManager.clearMinions(bossId)

    private fun summoning(summon: () -> Unit) {
        mockConstruction(PokemonProperties::class.java) { properties, _ ->
            whenever(properties.create(anyOrNull())).thenReturn(minion)
        }.use {
            mockConstruction(PokemonEntity::class.java) { entity, _ ->
                whenever(entity.pokemon).thenReturn(minion)
            }.use { summon() }
        }
    }

    @Test
    fun `minions get the given scale`() {
        summoning { BossMinionManager.summonMinions(boss, "zubat", 1, scale = 1.5f) }

        verify(minion).scaleModifier = 1.5f
    }

    @Test
    fun `minions without a scale stay slightly smaller`() {
        summoning { BossMinionManager.summonMinions(boss, "zubat", 1) }

        verify(minion).scaleModifier = 0.8f
    }

    @Test
    fun `a scale that is not above zero is rejected before anything spawns`() {
        listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY).forEach { scale ->
            assertThrows(IllegalArgumentException::class.java) {
                summoning { BossMinionManager.summonMinions(boss, "zubat", 1, scale = scale) }
            }
        }

        verifyNoInteractions(minion)
    }
}
