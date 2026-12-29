package com.novaco.luxapi.commons.leaderboard

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

class LeaderboardManagerTest {

    @AfterEach
    fun tearDown() {
        LeaderboardManager.getIds().toList().forEach { LeaderboardManager.remove(it) }
    }

    @Test
    fun `test getOrCreate returns the same instance for the same id`() {
        val first = LeaderboardManager.getOrCreate("kills")
        val second = LeaderboardManager.getOrCreate("kills")

        assertSame(first, second)
    }

    @Test
    fun `test get returns null for an unregistered id`() {
        assertNull(LeaderboardManager.get("nonexistent"))
    }

    @Test
    fun `test remove drops the leaderboard from the registry`() {
        LeaderboardManager.getOrCreate("playtime")
        assertNotNull(LeaderboardManager.get("playtime"))

        LeaderboardManager.remove("playtime")

        assertNull(LeaderboardManager.get("playtime"))
    }

    @Test
    fun `test getIds reflects all currently registered leaderboards`() {
        LeaderboardManager.getOrCreate("balance")
        LeaderboardManager.getOrCreate("kills")

        val ids = LeaderboardManager.getIds()

        assertTrue(ids.containsAll(listOf("balance", "kills")))
    }

    @Test
    fun `the ids are a copy`() {
        LeaderboardManager.getOrCreate("balance")
        val ids = LeaderboardManager.getIds()

        LeaderboardManager.getOrCreate("kills")
        (ids as MutableSet<String>).remove("balance")

        assertTrue(ids.isEmpty())
        assertEquals(setOf("balance", "kills"), LeaderboardManager.getIds())
    }

    @Test
    fun `asking for an ascending board fails when the existing one is descending`() {
        LeaderboardManager.getOrCreate("time")

        assertThrows(IllegalArgumentException::class.java) { LeaderboardManager.getOrCreate("time", ascending = true) }
    }

    @Test
    fun `an ascending board can be fetched without repeating the order`() {
        val board = LeaderboardManager.getOrCreate("time", ascending = true)

        assertSame(board, LeaderboardManager.getOrCreate("time"))
        assertSame(board, LeaderboardManager.getOrCreate("time", ascending = true))
    }
}
