package com.novaco.luxapi.commons.event.player

import com.novaco.luxapi.commons.chat.placeholder.DefaultPlayerProvider
import com.novaco.luxapi.commons.chat.placeholder.PlaceholderManager
import com.novaco.luxapi.commons.chat.placeholder.PlaceholderProvider
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.testing.FakeLuxPlayer
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class PlayerChatEventTest {

    @Test
    fun `test message rendering replaces message placeholder`() {
        PlaceholderManager.register(DefaultPlayerProvider())
        val player = FakeLuxPlayer("Novaco")
        val rawMessage = "Hello server!"
        val format = "<%player_name%> %message%"

        val event = PlayerChatEvent(
            player = player,
            message = rawMessage,
            format = format,
            recipients = mutableSetOf()
        )

        val rendered = event.getRenderedMessage()

        assertEquals("<Novaco> Hello server!", rendered, "The format's tags should be replaced by the player's name and the raw message.")
    }

    @Test
    fun `test event cancellation state`() {
        val event = PlayerChatEvent(FakeLuxPlayer("Tester"), "Test", "<%player_name%> %message%", mutableSetOf())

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
        val event = PlayerChatEvent(FakeLuxPlayer("Ann"), "%chattest_text%", "[%chattest_format%] %message%", mutableSetOf())

        assertEquals("[resolved-format] %chattest_text%", event.getRenderedMessage())
    }

    @Test
    fun `only a real change counts as modified`() {
        val ann = FakeLuxPlayer("Ann")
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
        val event = PlayerChatEvent(FakeLuxPlayer("Ann"), "hi", "%chatnick_name%: %message%", mutableSetOf())

        assertEquals("%message%: hi", event.getRenderedMessage())
    }
}
