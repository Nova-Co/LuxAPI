package com.novaco.luxapi.core.loot

import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import kotlin.random.Random

class WeightedLootTableTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    @Test
    fun `an empty table gives nothing`() {
        assertNull(WeightedLootTable().roll())
        assertEquals(emptyList<ItemStack>(), WeightedLootTable().rollMultiple(3))
    }

    @Test
    fun `entries are picked by weight and amounts stay in range`() {
        val table = WeightedLootTable()
            .addEntry(weight = 3, minAmount = 1, maxAmount = 4) { ItemStack(Items.STICK) }
            .addEntry(weight = 1) { ItemStack(Items.DIAMOND) }

        val rolls = table.rollMultiple(4000, Random(1))

        val (sticks, diamonds) = rolls.partition { it.item == Items.STICK }
        assertEquals(4000, rolls.size)
        assertTrue(diamonds.size in 900..1100, "diamonds: ${diamonds.size}")
        assertEquals(setOf(1, 2, 3, 4), sticks.map { it.count }.toSet())
        assertEquals(setOf(1), diamonds.map { it.count }.toSet())
    }

    @Test
    fun `a weight or an amount that makes no sense is refused`() {
        assertThrows(IllegalArgumentException::class.java) { WeightedLootTable().addEntry(0) { ItemStack(Items.STICK) } }
        assertThrows(IllegalArgumentException::class.java) { WeightedLootTable().addEntry(1, 0) { ItemStack(Items.STICK) } }
        assertThrows(IllegalArgumentException::class.java) { WeightedLootTable().addEntry(1, 3, 2) { ItemStack(Items.STICK) } }
    }

    @Test
    fun `a registered table is found by its ID`() {
        val table = WeightedLootTable()

        LootManager.registerTable("weighted_loot_table_test", table)

        assertSame(table, LootManager.getTable("weighted_loot_table_test"))
        assertNull(LootManager.getTable("weighted_loot_table_test_missing"))
    }
}
