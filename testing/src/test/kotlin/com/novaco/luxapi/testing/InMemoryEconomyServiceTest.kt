package com.novaco.luxapi.testing

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

class InMemoryEconomyServiceTest {

    private val economy = InMemoryEconomyService()
    private val player = FakeLuxPlayer("Investor")

    @Test
    fun `initial balance is zero`() {
        assertEquals(0.0, economy.getBalance(player))
    }

    @Test
    fun `deposit using UUID`() {
        assertTrue(economy.deposit(player.uniqueId, 500.0))
        assertEquals(500.0, economy.getBalance(player))
    }

    @Test
    fun `withdraw and bounds checking`() {
        economy.deposit(player.uniqueId, 1000.0)

        assertTrue(economy.withdraw(player, 400.0))
        assertEquals(600.0, economy.getBalance(player))

        assertFalse(economy.withdraw(player, 1000.0))
        assertEquals(600.0, economy.getBalance(player))
    }

    @Test
    fun `hasEnough`() {
        economy.deposit(player.uniqueId, 250.0)

        assertTrue(economy.hasEnough(player, 200.0))
        assertTrue(economy.hasEnough(player, 250.0))
        assertFalse(economy.hasEnough(player, 300.0))
    }

    @Test
    fun `works for offline players`() {
        val offline = UUID.randomUUID()

        assertTrue(economy.deposit(offline, 100.0))
        assertTrue(economy.hasEnough(offline, 100.0))
        assertTrue(economy.withdraw(offline, 30.0))
        assertEquals(70.0, economy.getBalance(offline))
    }

    @Test
    fun `negative and non-finite amounts change nothing`() {
        val account = player.uniqueId
        economy.deposit(account, 100.0)

        listOf(-1.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY).forEach { amount ->
            assertFalse(economy.deposit(account, amount), "deposit $amount")
            assertFalse(economy.withdraw(account, amount), "withdraw $amount")
            assertFalse(economy.withdraw(player, amount), "withdraw $amount from the player")
            assertFalse(economy.hasEnough(account, amount), "hasEnough $amount")
        }

        assertEquals(100.0, economy.getBalance(account))
    }

    @Test
    fun `overdrawing from many threads never goes below zero`() {
        val account = player.uniqueId
        economy.deposit(account, 100.0)
        val successes = AtomicInteger()

        List(8) {
            thread { repeat(50) { if (economy.withdraw(account, 1.0)) successes.incrementAndGet() } }
        }.forEach { it.join() }

        assertEquals(100, successes.get())
        assertEquals(0.0, economy.getBalance(account))
    }
}
