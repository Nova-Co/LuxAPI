package com.novaco.luxapi.core.chat

import net.minecraft.SharedConstants
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundUpdateAdvancementsPacket
import net.minecraft.server.Bootstrap
import net.minecraft.server.PlayerAdvancements
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.network.ServerGamePacketListenerImpl
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.mockingDetails
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`

class ToastUtilsTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun initMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val connection = mock(ServerGamePacketListenerImpl::class.java)
    private val advancements = mock(PlayerAdvancements::class.java)
    private val player = mock(ServerPlayer::class.java).also {
        it.connection = connection
        `when`(it.advancements).thenReturn(advancements)
    }

    private fun sentPackets(): List<ClientboundUpdateAdvancementsPacket> =
        mockingDetails(connection).invocations.map { it.arguments.firstOrNull() }
            .filterIsInstance<ClientboundUpdateAdvancementsPacket>()

    @Test
    fun `a toast is a finished advancement that is removed again`() {
        ToastUtils.sendToast(player, ItemStack(Items.DIAMOND), Component.literal("Title"))

        val (shown, removed) = sentPackets()
        val holder = shown.added.single()
        val display = holder.value().display().orElseThrow()
        assertEquals("Title", display.title.string)
        assertTrue(display.icon.`is`(Items.DIAMOND))
        assertTrue(display.shouldShowToast())
        assertTrue(shown.progress.getValue(holder.id()).isDone)
        assertEquals(setOf(holder.id()), removed.removed)
        assertTrue(removed.added.isEmpty())
        assertFalse(shown.shouldReset())
        assertFalse(removed.shouldReset())
    }

    @Test
    fun `a toast leaves the advancements of the player alone`() {
        ToastUtils.sendToast(player, ItemStack(Items.DIAMOND), Component.literal("Title"))

        verifyNoInteractions(advancements)
    }
}
