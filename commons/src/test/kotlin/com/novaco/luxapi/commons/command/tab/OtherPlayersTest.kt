package com.novaco.luxapi.commons.command.tab

import com.novaco.luxapi.commons.command.injector.impl.DummyCommandSender
import com.novaco.luxapi.testing.FakeLuxPlayer
import com.novaco.luxapi.testing.LuxTestServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class OtherPlayersTest {

    private lateinit var server: LuxTestServer
    private lateinit var steve: FakeLuxPlayer

    @BeforeEach
    fun setup() {
        server = LuxTestServer()
        steve = server.join("Steve")
        server.join("Alex")
    }

    @AfterEach
    fun tearDown() = server.close()

    @Test
    fun `leaves out the sender and matches what is typed`() {
        assertEquals(listOf("Alex"), OtherPlayers().getSuggestions(steve, arrayOf("")))
        assertEquals(emptyList<String>(), OtherPlayers().getSuggestions(steve, arrayOf("st")))
    }

    @Test
    fun `offers everyone to the console`() {
        assertEquals(listOf("Steve", "Alex"), OtherPlayers().getSuggestions(DummyCommandSender(), arrayOf("")))
    }
}
