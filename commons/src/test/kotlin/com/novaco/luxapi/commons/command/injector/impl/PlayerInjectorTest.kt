package com.novaco.luxapi.commons.command.injector.impl

import com.novaco.luxapi.commons.command.exception.CommandParseException
import com.novaco.luxapi.commons.player.PlayerManager
import com.novaco.luxapi.commons.service.ServiceManager
import com.novaco.luxapi.testing.LuxTestServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.UUID

class PlayerInjectorTest {

    private lateinit var server: LuxTestServer
    private lateinit var injector: PlayerInjector
    private lateinit var dummySender: DummyCommandSender

    @BeforeEach
    fun setup() {
        server = LuxTestServer()
        injector = PlayerInjector(ServiceManager.get(PlayerManager::class.java)!!)
        dummySender = DummyCommandSender()
    }

    @AfterEach
    fun tearDown() = server.close()

    @Test
    fun `test successful player injection`() {
        val targetUuid = UUID.randomUUID()
        server.join("NovacoAdmin", targetUuid)

        val args = arrayOf("NovacoAdmin")
        val injected = injector.instantiate(dummySender, args, 0)

        assertNotNull(injected)
        assertEquals("NovacoAdmin", injected?.name)
        assertEquals(targetUuid, injected?.uniqueId)
    }

    @Test
    fun `test injection fails when player is offline`() {
        val args = arrayOf("OfflineUser")

        val exception = assertThrows(CommandParseException::class.java) {
            injector.instantiate(dummySender, args, 0)
        }

        assertTrue(exception.message!!.contains("Could not find player"), "Should throw specific error for offline players.")
    }

    @Test
    fun `test injection fails when argument is missing`() {
        val args = emptyArray<String>()

        assertThrows(CommandParseException::class.java) {
            injector.instantiate(dummySender, args, 0)
        }
    }

    @Test
    fun `test suggestions filter online players by partial name prefix`() {
        server.join("NovacoAdmin")
        server.join("NovacoDev")
        server.join("SomeoneElse")

        val suggestions = injector.getSuggestions(dummySender, arrayOf("nov"), 0)

        assertEquals(setOf("NovacoAdmin", "NovacoDev"), suggestions.toSet())
    }

    @Test
    fun `test suggestions with no partial token returns all online players`() {
        server.join("NovacoAdmin")

        val suggestions = injector.getSuggestions(dummySender, arrayOf(""), 0)

        assertEquals(listOf("NovacoAdmin"), suggestions)
    }
}