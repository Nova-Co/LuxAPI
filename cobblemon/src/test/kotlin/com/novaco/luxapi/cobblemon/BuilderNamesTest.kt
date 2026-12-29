package com.novaco.luxapi.cobblemon

import com.cobblemon.mod.common.pokemon.Pokemon
import com.novaco.luxapi.cobblemon.battle.LuxBattleBuilder
import com.novaco.luxapi.cobblemon.dialogue.DialogueBuilder
import com.novaco.luxapi.cobblemon.item.PokemonItemBuilder
import com.novaco.luxapi.cobblemon.pokemon.WildPokemonBuilder
import com.novaco.luxapi.commons.player.LuxPlayer
import net.minecraft.SharedConstants
import net.minecraft.network.chat.Component
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.TestFactory
import org.mockito.kotlin.mock
import java.lang.reflect.Modifier

/**
 * Every deprecated `setX` of a builder must configure the same thing as its short name.
 */
@Suppress("DEPRECATION")
class BuilderNamesTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val player = mock<LuxPlayer>()
    private val pokemon = mock<Pokemon>()

    private fun stateOf(builder: Any): Map<String, Any?> = builder.javaClass.declaredFields
        .filter { !Modifier.isStatic(it.modifiers) && it.name != "logger" }
        .associate { field ->
            field.isAccessible = true
            field.name to field.get(builder)
        }

    private fun <B : Any> sameEffect(name: String, create: () -> B, old: B.() -> B, new: B.() -> B): DynamicTest =
        dynamicTest(name) {
            val renamed = stateOf(create().new())

            assertNotEquals(stateOf(create()), renamed)
            assertEquals(stateOf(create().old()), renamed)
        }

    private fun wild(name: String, old: WildPokemonBuilder.() -> WildPokemonBuilder, new: WildPokemonBuilder.() -> WildPokemonBuilder) =
        sameEffect(name, { WildPokemonBuilder("pikachu") }, old, new)

    @TestFactory
    fun `old names of WildPokemonBuilder`() = listOf(
        wild("level", { setLevel(80) }, { level(80) }),
        wild("shiny", { setShiny() }, { shiny() }),
        wild("customName", { setCustomName("Lord") }, { customName("Lord") }),
        wild("ivs", { setIVs(1, 2, 3, 4, 5, 6) }, { ivs(1, 2, 3, 4, 5, 6) }),
        wild("evs", { setEVs(1, 2, 3, 4, 5, 6) }, { evs(1, 2, 3, 4, 5, 6) }),
        wild("flawless", { setFlawless() }, { flawless() }),
        wild("immovable", { setImmovable() }, { immovable() }),
        wild("invulnerable", { setInvulnerable() }, { invulnerable() }),
        wild("bossBar", { setBossBar("Boss") }, { bossBar("Boss") }),
        wild("glowing", { setGlowing() }, { glowing() }),
        wild("persistent", { setPersistent(false) }, { persistent(false) }),
        wild("knockbackResistant", { setKnockbackResistant() }, { knockbackResistant() }),
        wild("bossId", { setBossId("raid") }, { bossId("raid") }),
        wild("uncatchable", { setUncatchable() }, { uncatchable() }),
        wild("scale", { setScale(2.0f) }, { scale(2.0f) }),
        wild("customMaxHealth", { setCustomMaxHealth(500.0) }, { customMaxHealth(500.0) }),
        wild("disableExp", { setDisableExp() }, { disableExp() }),
        wild("permission", { setPermission("raid.fight") }, { permission("raid.fight") })
    )

    @TestFactory
    fun `old names of the other builders`(): List<DynamicTest> {
        val name = Component.literal("Star")
        val texture = "cobblemon:textures/gui/dialogue/custom.png"
        return listOf(
            sameEffect("item name", { PokemonItemBuilder(pokemon) }, { setName(name) }, { name(name) }),
            sameEffect("item amount", { PokemonItemBuilder(pokemon) }, { setAmount(3) }, { amount(3) }),
            sameEffect("doubleBattle", { LuxBattleBuilder(player) }, { setDoubleBattle(true) }, { doubleBattle(true) }),
            sameEffect("background", { DialogueBuilder() }, { setBackground(texture) }, { background(texture) })
        )
    }
}
