package com.novaco.luxapi.commons.event.player

import com.novaco.luxapi.commons.chat.placeholder.PlaceholderManager
import com.novaco.luxapi.commons.chat.placeholder.PlaceholderProvider
import com.novaco.luxapi.commons.math.Vector3D
import com.novaco.luxapi.commons.player.LuxPlayer
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.UUID

/**
 * A dummy player strictly for testing the chat event.
 */
class DummyChatPlayer(override val name: String) : LuxPlayer {
    override val uniqueId: UUID = UUID.randomUUID()
    override val parent: Any = Any()
    override val locale: String = "en_us"
    override val position: Vector3D = Vector3D(0.0, 0.0, 0.0)

    override fun sendMessage(message: String) {}
    override fun hasPermission(permission: String): Boolean = true
    override fun isPlayer(): Boolean = true
    override fun sendTitle(title: String, subtitle: String) {}
    override fun kick(reason: String) {}
}

class PlayerChatEventTest {

    @Test
    fun `test message rendering replaces message placeholder`() {
        val player = DummyChatPlayer("Novaco")
        val rawMessage = "Hello server!"
        val format = "<%player_name%> %message%"

        val event = PlayerChatEvent(
            player = player,
            message = rawMessage,
            format = format,
            recipients = mutableSetOf()
        )

        val rendered = event.getRenderedMessage()

        // Note: The %player_name% placeholder is handled separately by PlaceholderManager.
        // The getRenderedMessage() specifically targets %message%.
        assertEquals("<%player_name%> Hello server!", rendered, "The %message% tag should be correctly replaced by the raw message.")
    }

    @Test
    fun `test event cancellation state`() {
        val event = PlayerChatEvent(DummyChatPlayer("Tester"), "Test", "<%player_name%> %message%", mutableSetOf())

        assertFalse(event.isCancelled, "Chat events should default to not cancelled.")

        event.isCancelled = true
        assertTrue(event.isCancelled, "Chat event cancellation state should be mutable.")
    }

    @Test
    fun `placeholders are resolved in the format but not in the player's text`() {
        PlaceholderManager.register(object : PlaceholderProvider {
            override fun identifier() = "chattest"
            override fun onPlaceholderRequest(player: LuxPlayer?, params: String) = "resolved-$params"
        })
        val event = PlayerChatEvent(DummyChatPlayer("Ann"), "%chattest_text%", "[%chattest_format%] %message%", mutableSetOf())

        assertEquals("[resolved-format] %chattest_text%", event.getRenderedMessage())
    }

    @Test
    fun `only a real change counts as modified`() {
        val ann = DummyChatPlayer("Ann")
        val event = PlayerChatEvent(ann, "hi", recipients = mutableSetOf(ann))
        assertFalse(event.isModified)

        event.message = "bye"
        assertTrue(event.isModified)
        event.message = "hi"
        assertFalse(event.isModified)

        event.recipients.clear()
        assertTrue(event.isModified)
    }

    @Test
    fun `a placeholder value that contains the message tag stays as it is`() {
        PlaceholderManager.register(object : PlaceholderProvider {
            override fun identifier() = "chatnick"
            override fun onPlaceholderRequest(player: LuxPlayer?, params: String) = "%message%"
        })
        val event = PlayerChatEvent(DummyChatPlayer("Ann"), "hi", "%chatnick_name%: %message%", mutableSetOf())

        assertEquals("%message%: hi", event.getRenderedMessage())
    }
}
