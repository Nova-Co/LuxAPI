package com.novaco.luxapi.bukkit.event

import com.novaco.luxapi.bukkit.player.BukkitLuxPlayer
import com.novaco.luxapi.bukkit.player.BukkitPlayerManager
import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.event.Subscribe
import com.novaco.luxapi.commons.event.player.PlayerChatEvent
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.player.AsyncPlayerChatEvent
import org.bukkit.plugin.EventExecutor
import org.bukkit.plugin.Plugin
import org.bukkit.plugin.RegisteredListener
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import java.util.UUID

/**
 * Checks when the bridge delivers chat itself and when it leaves it to the server.
 */
class BukkitChatBridgeTest {

    private val received = mutableListOf<String>()
    private val ann = player("Ann")
    private val bob = player("Bob")
    private var change: (PlayerChatEvent) -> Unit = {}
    private var seen: PlayerChatEvent? = null

    /**
     * Records the event and applies the change of the current test.
     */
    @Subscribe
    fun onChat(event: PlayerChatEvent) {
        seen = event
        change(event)
    }

    @BeforeEach
    fun setUp() = EventBus.register(this)

    @AfterEach
    fun tearDown() = EventBus.unregister(this)

    @Test
    fun `chat that another plugin cancelled is ignored`() {
        change = { it.message = "Bye" }

        assertTrue(send("Hello", cancelled = true).isCancelled)
        assertNull(seen)
        assertEquals(emptyList<String>(), received)
    }

    @Test
    fun `the bridge runs after plugins with a lower priority`() {
        assertEquals(EventPriority.HIGHEST, chatListener().priority)
    }

    @Test
    fun `chat that no listener changed is left to the server`() {
        assertFalse(send("Hello").isCancelled)
        assertEquals(2, seen?.recipients?.size)
        assertEquals(emptyList<String>(), received)
    }

    @Test
    fun `cancelled chat reaches nobody`() {
        change = { it.isCancelled = true }

        assertTrue(send("Hello").isCancelled)
        assertEquals(emptyList<String>(), received)
    }

    @Test
    fun `changed chat is delivered once by LuxAPI`() {
        change = { event ->
            event.format = "> %message%"
            event.recipients.removeIf { it.uniqueId == bob.uniqueId }
        }

        assertTrue(send("Hello").isCancelled)
        assertEquals(listOf("Ann: > Hello"), received)
    }

    private fun send(text: String, cancelled: Boolean = false): AsyncPlayerChatEvent {
        val event = AsyncPlayerChatEvent(false, ann, text, mutableSetOf(ann, bob))
        event.isCancelled = cancelled
        chatListener().callEvent(event)
        return event
    }

    /**
     * Wraps the bridge the way Bukkit does, with the settings from its own annotation.
     */
    private fun chatListener(): RegisteredListener {
        val known = listOf(ann, bob).associate { it.uniqueId to BukkitLuxPlayer(it) }
        val manager = mock<BukkitPlayerManager> {
            on { getPlayer(any<UUID>()) } doAnswer { known[it.getArgument(0)] }
        }
        val plugin = mock<Plugin>()
        val bridge = BukkitEventBridge(plugin, manager)
        val settings = BukkitEventBridge::class.java
            .getMethod("onChat", AsyncPlayerChatEvent::class.java)
            .getAnnotation(EventHandler::class.java)
        val executor = EventExecutor { _, event -> bridge.onChat(event as AsyncPlayerChatEvent) }
        return RegisteredListener(bridge, executor, settings.priority, plugin, settings.ignoreCancelled)
    }

    private fun player(name: String): Player {
        val id = UUID.randomUUID()
        return mock {
            on { this.name } doReturn name
            on { uniqueId } doReturn id
            on { sendMessage(any<String>()) } doAnswer {
                received += "$name: ${it.getArgument<String>(0)}"
                Unit
            }
        }
    }
}
