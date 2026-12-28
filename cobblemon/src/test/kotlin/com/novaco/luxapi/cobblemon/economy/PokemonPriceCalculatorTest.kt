package com.novaco.luxapi.cobblemon.economy

import com.cobblemon.mod.common.api.abilities.AbilityPool
import com.cobblemon.mod.common.pokemon.FormData
import com.cobblemon.mod.common.pokemon.IVs
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.pokemon.Species
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.player.PlayerManager
import com.novaco.luxapi.commons.service.ServiceManager
import net.minecraft.SharedConstants
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.util.UUID

@Suppress("DEPRECATION")
class PokemonPriceCalculatorTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    @AfterEach
    fun removePlayerManager() {
        ServiceManager.unregister(PlayerManager::class.java)
    }

    private fun pikachu(): Pokemon {
        val form = mock<FormData>()
        whenever(form.labels).thenReturn(mutableSetOf())
        whenever(form.abilities).thenReturn(AbilityPool())
        val species = mock<Species>()
        whenever(species.resourceIdentifier).thenReturn(ResourceLocation.parse("cobblemon:pikachu"))
        val ivs = mock<IVs>()
        val pokemon = mock<Pokemon>()
        whenever(pokemon.form).thenReturn(form)
        whenever(pokemon.species).thenReturn(species)
        whenever(pokemon.ivs).thenReturn(ivs)
        return pokemon
    }

    @Test
    fun `online player who has not caught the species gets the discovery bonus`() {
        val uuid = UUID.randomUUID()
        val pokemon = pikachu()
        val offlinePrice = PokemonPriceCalculator.appraise(uuid, pokemon, 100.0)

        val player = mock<LuxPlayer>()
        val manager = mock<PlayerManager>()
        whenever(manager.getPlayer(uuid)).thenReturn(player)
        ServiceManager.register(PlayerManager::class.java, manager)
        val onlinePrice = PokemonPriceCalculator.appraise(uuid, pokemon, 100.0)

        assertEquals(offlinePrice * 1.5, onlinePrice, 0.001)
    }
}
