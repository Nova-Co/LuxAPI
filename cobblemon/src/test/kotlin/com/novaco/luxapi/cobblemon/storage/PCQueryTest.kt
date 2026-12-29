package com.novaco.luxapi.cobblemon.storage

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.pokemon.stats.Stats
import com.cobblemon.mod.common.api.storage.PokemonStoreManager
import com.cobblemon.mod.common.api.storage.pc.PCStore
import com.cobblemon.mod.common.pokemon.FormData
import com.cobblemon.mod.common.pokemon.IVs
import com.cobblemon.mod.common.pokemon.Pokemon
import com.novaco.luxapi.cobblemon.pokemon.isMaxLevelAndFlawless
import com.novaco.luxapi.commons.player.LuxPlayer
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

/**
 * Checks the IV average and the rarity filter of a PC, and the check for a flawless level 100 Pokemon.
 */
class PCQueryTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val originalStorage = Cobblemon.storage

    @AfterEach
    fun restoreStorage() {
        Cobblemon.storage = originalStorage
    }

    private fun pokemon(iv: Int = 0, level: Int = 1, vararg labels: String): Pokemon {
        val ivs = IVs()
        Stats.PERMANENT.forEach { ivs[it] = iv }
        val form = mock<FormData>()
        whenever(form.labels).thenReturn(labels.toMutableSet())
        val pokemon = mock<Pokemon>()
        whenever(pokemon.ivs).thenReturn(ivs)
        whenever(pokemon.level).thenReturn(level)
        whenever(pokemon.form).thenReturn(form)
        return pokemon
    }

    private fun playerWith(vararg stored: Pokemon): LuxPlayer {
        val serverPlayer = mock<ServerPlayer>()
        val pc = mock<PCStore>()
        whenever(pc.iterator()).thenAnswer { stored.toMutableList().iterator() }
        val storage = mock<PokemonStoreManager>()
        whenever(storage.getPC(serverPlayer)).thenReturn(pc)
        Cobblemon.storage = storage
        val player = mock<LuxPlayer>()
        whenever(player.handle).thenReturn(serverPlayer)
        return player
    }

    @Test
    fun `the average covers every stored Pokemon`() {
        val player = playerWith(pokemon(iv = 31), pokemon(iv = 0))

        assertEquals(50.0, PCStorageManager.getAverageIvPercentage(player), 0.001)
        assertEquals(50.0, player.getAverageIvPercentageInPC(), 0.001)
        assertEquals(0.0, playerWith().getAverageIvPercentageInPC())
    }

    @Test
    fun `the rarity filter finds Legendary, Mythical and Ultra Beast Pokemon`() {
        val legendary = pokemon(labels = arrayOf("legendary"))
        val mythical = pokemon(labels = arrayOf("mythical"))
        val ultraBeast = pokemon(labels = arrayOf("ultra_beast"))
        val player = playerWith(legendary, pokemon(labels = arrayOf("gen1")), mythical, ultraBeast)

        assertEquals(listOf(legendary, mythical, ultraBeast), player.getSpecialRarityInPC())
    }

    @Test
    fun `only a level 100 Pokemon with full IVs passes the check`() {
        assertTrue(pokemon(iv = 31, level = 100).isMaxLevelAndFlawless())
        assertFalse(pokemon(iv = 31, level = 99).isMaxLevelAndFlawless())
        assertFalse(pokemon(iv = 30, level = 100).isMaxLevelAndFlawless())
    }
}
