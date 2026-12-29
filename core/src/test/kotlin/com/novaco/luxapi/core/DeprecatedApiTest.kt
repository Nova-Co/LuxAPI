package com.novaco.luxapi.core

import com.novaco.luxapi.core.effect.EntityGlowUtils
import com.novaco.luxapi.core.effect.PotionUtils
import com.novaco.luxapi.core.item.PlayerCooldownUtils
import com.novaco.luxapi.core.server.WorldStateUtils
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.lang.reflect.Modifier

/**
 * Checks that API which leaves in 2.0 is still there and tells its users.
 */
class DeprecatedApiTest {

    private fun deprecatedMethods(type: Class<*>): Map<String, Boolean> = type.declaredMethods
        .filter { Modifier.isPublic(it.modifiers) && !it.isSynthetic }
        .associate { it.name to it.isAnnotationPresent(Deprecated::class.java) }

    @Test
    fun `helpers that only call one Minecraft method are marked as deprecated`() {
        assertEquals(
            mapOf("setGlowing" to true, "isGlowing" to true),
            deprecatedMethods(EntityGlowUtils::class.java)
        )
        assertEquals(
            mapOf("getTime" to true, "setTime" to true, "setWeather" to true, "setDifficulty" to true),
            deprecatedMethods(WorldStateUtils::class.java)
        )
        assertEquals(
            mapOf("isOnCooldown" to true, "getCooldownPercent" to true, "setCooldown" to true, "clearCooldown" to true),
            deprecatedMethods(PlayerCooldownUtils::class.java)
        )
    }

    @Test
    fun `only customPotionItem stays in PotionUtils`() {
        assertEquals(
            mapOf("apply" to true, "clear" to true, "has" to true, "customPotionItem" to false),
            deprecatedMethods(PotionUtils::class.java)
        )
    }
}
