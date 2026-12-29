package com.novaco.luxapi.cobblemon.dialogue

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonImplementation
import com.cobblemon.mod.common.NetworkManager
import com.cobblemon.mod.common.api.dialogue.ActiveDialogue
import com.cobblemon.mod.common.api.dialogue.DialogueManager
import com.cobblemon.mod.common.api.scheduling.ServerRealTimeTaskTracker
import com.novaco.luxapi.commons.player.LuxPlayer
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import java.util.UUID

/**
 * Opens real Cobblemon dialogues and moves Cobblemon's real-time task clock by hand.
 */
class DialogueTimeoutTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    @BeforeEach
    fun setUp() {
        val overworld = mock<ServerLevel>()
        val running = mock<MinecraftServer> { on { overworld() } doReturn overworld }
        val network = mock<NetworkManager>()
        Cobblemon.implementation = mock<CobblemonImplementation> {
            on { server() } doReturn running
            on { networkManager } doReturn network
        }
        ServerRealTimeTaskTracker.clear()
    }

    @AfterEach
    fun tearDown() {
        ServerRealTimeTaskTracker.clear()
        DialogueManager.activeDialogues.clear()
    }

    private fun player(): LuxPlayer {
        val serverPlayer = mock<ServerPlayer> { on { uuid } doReturn UUID.randomUUID() }
        return mock { on { handle } doReturn serverPlayer }
    }

    private fun pass(seconds: Float) = ServerRealTimeTaskTracker.update(seconds)

    private fun textPages(timeout: Float?, onTimeout: ((ActiveDialogue) -> Unit)? = null): List<DialogueBuilder> = listOf(
        DialogueBuilder().addPage("first", null, "Hello", "second", timeoutSeconds = timeout, onTimeout = onTimeout),
        DialogueBuilder().addDynamicPage("first", null, { "Hello" }, "second", timeoutSeconds = timeout, onTimeout = onTimeout)
    ).map { it.addPage(id = "second", text = "Bye") }

    @Test
    fun `page closes when its time is up`() {
        textPages(timeout = 3F).forEach { builder ->
            val dialogue = builder.buildAndOpen(player())

            pass(2F)
            assertTrue(dialogue.isActive())
            pass(1.5F)
            assertFalse(dialogue.isActive())
        }
    }

    @Test
    fun `timeout action replaces the close and runs once`() {
        var timeouts = 0
        textPages(timeout = 3F, onTimeout = { timeouts++ }).forEach { builder ->
            val dialogue = builder.buildAndOpen(player())

            pass(4F)
            pass(4F)

            assertTrue(dialogue.isActive())
        }
        assertEquals(2, timeouts)
    }

    @Test
    fun `reading the lines again does not start a second timer`() {
        var timeouts = 0
        textPages(timeout = 3F, onTimeout = { timeouts++ }).forEach { builder ->
            val dialogue = builder.buildAndOpen(player())
            dialogue.currentPage.lines.forEach { it(dialogue) }
            pass(4F)
            dialogue.currentPage.lines.forEach { it(dialogue) }
            pass(4F)
        }
        assertEquals(2, timeouts)
    }

    @Test
    fun `timeout is dropped once the player moves on`() {
        var timeouts = 0
        textPages(timeout = 3F, onTimeout = { timeouts++ }).forEach { builder ->
            val dialogue = builder.buildAndOpen(player())
            dialogue.activeInput.handle("")

            pass(4F)

            assertEquals("second", dialogue.currentPage.id)
            assertTrue(dialogue.isActive())
        }
        assertEquals(0, timeouts)
    }

    @Test
    fun `returning to a page starts its time again`() {
        textPages(timeout = 3F).forEach { builder ->
            val dialogue = builder.buildAndOpen(player())
            pass(2F)
            dialogue.setPage(1)
            dialogue.setPage(0)

            pass(2F)
            assertTrue(dialogue.isActive())
            pass(1.5F)
            assertFalse(dialogue.isActive())
        }
    }

    @Test
    fun `players share a registered dialogue but not its time`() {
        textPages(timeout = 3F).forEach { builder ->
            builder.buildAndRegister("luxapi:timeout_test")
            val early = DialogueBuilder.openRegistered("luxapi:timeout_test", player())!!
            pass(2F)
            val late = DialogueBuilder.openRegistered("luxapi:timeout_test", player())!!

            pass(1.5F)

            assertFalse(early.isActive())
            assertTrue(late.isActive())
        }
    }

    @Test
    fun `page without a positive timeout stays open`() {
        (textPages(timeout = null) + textPages(timeout = 0F)).forEach { builder ->
            val dialogue = builder.buildAndOpen(player())

            pass(60F)

            assertTrue(dialogue.isActive())
        }
    }
}
