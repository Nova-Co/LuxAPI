package com.novaco.luxapi.cobblemon.boss.reward

import net.minecraft.SharedConstants
import net.minecraft.network.chat.Component
import net.minecraft.server.Bootstrap
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import org.apache.logging.log4j.Level
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.core.LogEvent
import org.apache.logging.log4j.core.Logger
import org.apache.logging.log4j.core.appender.AbstractAppender
import org.apache.logging.log4j.core.config.Property
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class RewardExtensionsTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val inventory = mock<Inventory>()
    private val player = mock<ServerPlayer>()

    @BeforeEach
    fun setUp() {
        whenever(player.inventory).thenReturn(inventory)
        whenever(player.name).thenReturn(Component.literal("Ash"))
    }

    @Test
    fun `a known item goes into the inventory`() {
        whenever(inventory.add(any<ItemStack>())).thenReturn(true)

        player.giveItem("minecraft:diamond", 3)

        val stack = argumentCaptor<ItemStack>()
        verify(inventory).add(stack.capture())
        assertEquals(Items.DIAMOND, stack.firstValue.item)
        assertEquals(3, stack.firstValue.count)
        verify(player, never()).drop(any<ItemStack>(), any<Boolean>())
    }

    @Test
    fun `an item that does not fit is dropped`() {
        whenever(inventory.add(any<ItemStack>())).thenReturn(false)

        player.giveItem("minecraft:diamond")

        verify(player).drop(any<ItemStack>(), eq(false))
    }

    @Test
    fun `a malformed item id gives nothing and is logged as a warning`() {
        assertRefusedWithWarning("Not An Id")
    }

    @Test
    fun `an unknown item id gives nothing and is logged as a warning`() {
        assertRefusedWithWarning("minecraft:no_such_item")
    }

    private fun assertRefusedWithWarning(itemId: String) {
        val events = captureLogs { player.giveItem(itemId) }

        verify(inventory, never()).add(any<ItemStack>())
        verify(player, never()).drop(any<ItemStack>(), any<Boolean>())
        assertEquals(1, events.size)
        assertEquals(Level.WARN, events.single().level)
        val message = events.single().message.formattedMessage
        assertTrue(itemId in message, message)
        assertTrue("Ash" in message, message)
    }

    /**
     * Runs [block] and returns everything the reward code logged.
     */
    private fun captureLogs(block: () -> Unit): List<LogEvent> {
        val events = mutableListOf<LogEvent>()
        val appender = object : AbstractAppender("capture", null, null, true, Property.EMPTY_ARRAY) {
            override fun append(event: LogEvent) {
                events += event.toImmutable()
            }
        }
        appender.start()
        val logger = LogManager.getLogger("LuxAPI Rewards") as Logger
        logger.addAppender(appender)
        try {
            block()
        } finally {
            logger.removeAppender(appender)
            appender.stop()
        }
        return events
    }
}
