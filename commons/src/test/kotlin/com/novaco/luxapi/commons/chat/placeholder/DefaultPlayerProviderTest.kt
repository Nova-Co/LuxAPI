package com.novaco.luxapi.commons.chat.placeholder

import com.novaco.luxapi.testing.FakeLuxPlayer
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class DefaultPlayerProviderTest {

    private lateinit var provider: DefaultPlayerProvider
    private lateinit var dummyPlayer: FakeLuxPlayer

    @BeforeEach
    fun setup() {
        provider = DefaultPlayerProvider()
        dummyPlayer = FakeLuxPlayer("NovacoAdmin")
    }

    @Test
    fun `test valid player placeholder resolutions`() {
        assertEquals("player", provider.identifier(), "Identifier must strictly be 'player'.")

        val nameResult = provider.onPlaceholderRequest(dummyPlayer, "name")
        assertEquals("NovacoAdmin", nameResult, "Should correctly resolve %player_name%.")

        val uuidResult = provider.onPlaceholderRequest(dummyPlayer, "uuid")
        assertEquals(dummyPlayer.uniqueId.toString(), uuidResult, "Should correctly resolve %player_uuid%.")
    }

    @Test
    fun `test invalid parameter returns null`() {
        val invalidResult = provider.onPlaceholderRequest(dummyPlayer, "unknown_stat")
        assertNull(invalidResult, "Unknown parameters should return null to remain unmodified.")
    }

    @Test
    fun `test null player context defaults to Guest`() {
        // Simulating the console or a system broadcast evaluating a placeholder
        val consoleResult = provider.onPlaceholderRequest(null, "name")
        assertEquals("Guest", consoleResult, "Null players should gracefully default to 'Guest'.")
    }
}