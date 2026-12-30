package com.novaco.luxapi.database.attribute

import com.novaco.luxapi.database.LuxDatabase
import com.novaco.luxapi.testing.FakeLuxPlayer
import com.novaco.luxapi.testing.LuxTestServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Uses attributes with [LuxTestServer] and no database, as consumers do in their tests.
 */
class InMemoryAttributesTest {

    data class Wallet(var coins: Int = 0)

    private val wallets = Attributes.player("test:memory-wallet") { Wallet() }

    @AfterEach
    fun tearDown() = Attributes.clear()

    private fun open() = LuxTestServer().also { LuxDatabase.init() }

    private fun LuxTestServer.wallet(player: FakeLuxPlayer): Wallet {
        scheduler.tickUntil { wallets[player] != null }
        return wallets[player]!!
    }

    @Test
    fun `attributes work with LuxTestServer`() = open().use { server ->
        val ash = server.join("Ash")
        server.wallet(ash).coins = 50
        server.quit(ash)
        assertNull(wallets[ash])

        val again = server.join("Ash")
        assertEquals(50, server.wallet(again).coins)
    }

    @Test
    fun `attributes are saved when the test server closes`() {
        val server = open()
        val ash = server.join("Ash")
        server.wallet(ash).coins = 7

        server.close()

        assertEquals("""{"coins":7}""", server.dataStore.entries["test:memory-wallet"]?.get(ash.uniqueId.toString()))
    }

    @Test
    fun `attributes in an object work in a second server`() {
        repeat(2) {
            open().use { server ->
                val ash = server.join("Ash")
                assertEquals(0, server.wallet(ash).coins)
                server.wallet(ash).coins = 9
                server.quit(ash)
                assertTrue(server.dataStore.entries.getValue("test:memory-wallet").values.single().contains("9"))
            }
        }
    }

    @Test
    fun `a failing data store leaves the value null`() = open().use { server ->
        server.dataStore.failure = IllegalStateException("offline")
        val ash = server.join("Ash")

        server.scheduler.tick(20)

        assertNull(wallets[ash])
    }
}
