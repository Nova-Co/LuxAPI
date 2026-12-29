package com.novaco.luxapi.cobblemon.chat

import com.cobblemon.mod.common.api.pokemon.stats.Stats
import com.cobblemon.mod.common.pokemon.EVs
import com.cobblemon.mod.common.pokemon.IVs
import com.cobblemon.mod.common.pokemon.Pokemon
import com.novaco.luxapi.cobblemon.util.PokemonInfoUtils
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

/**
 * Checks the exact stat lines players see in the party summary and the EV summary.
 */
class StatTextTest {

    private lateinit var pokemon: Pokemon

    @BeforeEach
    fun setUp() {
        SharedConstants.tryDetectVersion()
        Bootstrap.bootStrap()
        val order = listOf(Stats.HP, Stats.ATTACK, Stats.DEFENCE, Stats.SPECIAL_ATTACK, Stats.SPECIAL_DEFENCE, Stats.SPEED)
        val storedIvs = IVs().apply { order.forEachIndexed { index, stat -> set(stat, index + 1) } }
        val storedEvs = EVs().apply { order.forEachIndexed { index, stat -> set(stat, (index + 1) * 10) } }
        pokemon = mock {
            on { ivs } doReturn storedIvs
            on { evs } doReturn storedEvs
        }
    }

    @Test
    fun `party summary shows IVs and EVs in two rows`() {
        val expected = "&7HP: &a1 &8(&e10&8)  &7Atk: &a2 &8(&e20&8)  &7Def: &a3 &8(&e30&8)\n" +
            "&7SpA: &a4 &8(&e40&8)  &7SpD: &a5 &8(&e50&8)  &7Spe: &a6 &8(&e60&8)"

        assertEquals(expected, PartySummaryFormatter().buildStatsText(pokemon))
    }

    @Test
    fun `EV summary lists all stats`() {
        assertEquals(
            "HP: 10 | ATK: 20 | DEF: 30 | SP.ATK: 40 | SP.DEF: 50 | SPD: 60",
            PokemonInfoUtils.getEvSummary(pokemon)
        )
    }
}
