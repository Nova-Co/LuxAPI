package com.novaco.luxapi.core.effect

import net.minecraft.SharedConstants
import net.minecraft.core.component.DataComponents
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test

class FireworkBuilderTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun initMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private fun levelOf(builder: FireworkBuilder) = builder.build().get(DataComponents.FIREWORKS)?.flightDuration()

    @Test
    fun `flight level is stored on the rocket`() {
        assertEquals(3, levelOf(FireworkBuilder().flightLevel(3)))
    }

    @Test
    fun `a flight level the item cannot save is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { FireworkBuilder().flightLevel(-1) }
        assertThrows(IllegalArgumentException::class.java) { FireworkBuilder().flightLevel(256) }
    }

    @Test
    @Suppress("DEPRECATION")
    fun `the old name still sets the flight level`() {
        assertEquals(2, levelOf(FireworkBuilder().flightDuration(2)))
    }
}
