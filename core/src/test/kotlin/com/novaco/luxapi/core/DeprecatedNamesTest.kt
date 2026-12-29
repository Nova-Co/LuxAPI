package com.novaco.luxapi.core

import com.novaco.luxapi.core.loot.LootManager
import com.novaco.luxapi.core.loot.LootTable
import com.novaco.luxapi.core.scoreboard.ScoreboardManager
import com.novaco.luxapi.core.text.TextUtils
import net.minecraft.SharedConstants
import net.minecraft.network.chat.Component
import net.minecraft.server.Bootstrap
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test

/**
 * Checks that the old names, which leave in 2.0, still work.
 */
@Suppress("DEPRECATION")
class DeprecatedNamesTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    @Test
    fun `createScoreboard returns the same board as getOrCreateScoreboard`() {
        val board = ScoreboardManager.getOrCreateScoreboard("deprecated_names_test", Component.literal("Title"))

        assertSame(board, ScoreboardManager.createScoreboard("deprecated_names_test", Component.literal("Other")))

        ScoreboardManager.destroyScoreboard("deprecated_names_test") { null }
    }

    @Test
    fun `formatHex gives the same text as format`() {
        val raw = "&lA&#FF8800B"

        assertEquals(TextUtils.format(raw), TextUtils.formatHex(raw))
    }

    @Test
    fun `code written for LootTable still compiles and works`() {
        val table: LootTable = LootTable().addEntry(1) { ItemStack(Items.STICK) }

        LootManager.registerTable("deprecated_names_test", table)

        val found: LootTable? = LootManager.getTable("deprecated_names_test")
        assertEquals(Items.STICK, found?.roll()?.item)
    }
}
