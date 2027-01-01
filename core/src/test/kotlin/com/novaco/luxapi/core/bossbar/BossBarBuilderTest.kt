package com.novaco.luxapi.core.bossbar

import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test

class BossBarBuilderTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun initMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    @Test
    fun `color codes in the title become colors`() {
        val bar = buildBossBar("&cRaid &#00ffaaBoss") { }

        assertEquals("§cRaid Boss", bar.name.string)
        assertEquals(0x00ffaa, bar.name.siblings.single().style.color?.value)
    }
}
