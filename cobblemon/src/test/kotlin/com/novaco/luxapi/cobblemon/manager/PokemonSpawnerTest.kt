package com.novaco.luxapi.cobblemon.manager

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.pokemon.activestate.SentOutState
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.server.level.ServerLevel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mockConstruction
import org.mockito.kotlin.any
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * Checks that a spawned Pokemon knows its entity at once, so a battle started in the same tick finds it.
 */
class PokemonSpawnerTest {

    private lateinit var pokemon: Pokemon
    private lateinit var level: ServerLevel
    private lateinit var entity: PokemonEntity

    @BeforeEach
    fun setUp() {
        SharedConstants.tryDetectVersion()
        Bootstrap.bootStrap()
        pokemon = mock()
        level = mock()
        entity = mock()
        whenever(entity.pokemon).thenReturn(pokemon)
    }

    @Test
    fun `spawned Pokemon is linked to its entity in the same tick`() {
        whenever(level.addFreshEntity(entity)).thenReturn(true)

        val linkedTo = mutableListOf<Any?>()
        mockConstruction(SentOutState::class.java) { _, context -> linkedTo.addAll(context.arguments()) }.use { states ->
            assertTrue(PokemonSpawner.addToWorld(level, entity))

            assertEquals(listOf<Any?>(entity), linkedTo)
            inOrder(level, pokemon) {
                verify(level).addFreshEntity(entity)
                verify(pokemon).state = states.constructed().single()
            }
        }
    }

    @Test
    fun `Pokemon that could not spawn is not linked`() {
        whenever(level.addFreshEntity(entity)).thenReturn(false)

        assertFalse(PokemonSpawner.addToWorld(level, entity))

        verify(pokemon, never()).state = any()
    }
}
