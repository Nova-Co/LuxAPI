package com.novaco.luxapi.commons.economy

import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.player.PlayerManager
import com.novaco.luxapi.commons.service.ServiceManager
import com.novaco.luxapi.testing.FakeLuxPlayer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.UUID

/**
 * A mock implementation of the EconomyService interface for testing purposes.
 */
class MockEconomyService : EconomyService {
    private val balances = mutableMapOf<UUID, Double>()

    override fun getBalance(player: LuxPlayer): Double {
        return balances.getOrDefault(player.uniqueId, 0.0)
    }

    override fun hasEnough(player: LuxPlayer, amount: Double): Boolean {
        return getBalance(player) >= amount
    }

    override fun deposit(uuid: UUID, amount: Double): Boolean {
        if (amount < 0) return false
        balances[uuid] = balances.getOrDefault(uuid, 0.0) + amount
        return true
    }

    override fun withdraw(player: LuxPlayer, amount: Double): Boolean {
        if (amount < 0 || !hasEnough(player, amount)) return false
        balances[player.uniqueId] = getBalance(player) - amount
        return true
    }
}

private class OnlinePlayers(vararg players: LuxPlayer) : PlayerManager {
    private val online = players.toList()

    override fun getPlayer(name: String) = online.find { it.name == name }
    override fun getPlayer(uuid: UUID) = online.find { it.uniqueId == uuid }
    override fun getOnlinePlayers() = online
}

private class OfflineEconomyService(private val balances: MutableMap<UUID, Double>) : EconomyService {
    override fun getBalance(uuid: UUID) = balances[uuid] ?: 0.0
    override fun withdraw(uuid: UUID, amount: Double): Boolean {
        if (!hasEnough(uuid, amount)) return false
        balances[uuid] = getBalance(uuid) - amount
        return true
    }
    override fun deposit(uuid: UUID, amount: Double) = true.also { balances[uuid] = getBalance(uuid) + amount }
    override fun getBalance(player: LuxPlayer) = getBalance(player.uniqueId)
    override fun hasEnough(player: LuxPlayer, amount: Double) = hasEnough(player.uniqueId, amount)
    override fun withdraw(player: LuxPlayer, amount: Double) = withdraw(player.uniqueId, amount)
}

class EconomyServiceTest {

    private lateinit var economy: EconomyService
    private lateinit var testPlayer: FakeLuxPlayer

    @BeforeEach
    fun setup() {
        economy = MockEconomyService()
        testPlayer = FakeLuxPlayer()
    }

    @AfterEach
    fun tearDown() = ServiceManager.unregister(PlayerManager::class.java)

    @Test
    fun `a service without the UUID versions serves online players by UUID`() {
        val uuid = testPlayer.uniqueId
        ServiceManager.register(PlayerManager::class.java, OnlinePlayers(testPlayer))
        economy.deposit(uuid, 100.0)

        assertEquals(100.0, economy.getBalance(uuid))
        assertTrue(economy.hasEnough(uuid, 100.0))
        assertFalse(economy.hasEnough(uuid, 100.01))
        assertFalse(economy.withdraw(uuid, 100.01))
        assertTrue(economy.withdraw(uuid, 40.0))
        assertEquals(60.0, economy.getBalance(testPlayer))
    }

    @Test
    fun `a service without the UUID versions refuses offline players instead of guessing`() {
        val uuid = testPlayer.uniqueId
        ServiceManager.register(PlayerManager::class.java, OnlinePlayers())
        economy.deposit(uuid, 100.0)

        val calls = listOf<() -> Any>(
            { economy.getBalance(uuid) },
            { economy.hasEnough(uuid, 1.0) },
            { economy.withdraw(uuid, 1.0) }
        )
        calls.forEach { call ->
            val error = assertThrows(UnsupportedOperationException::class.java) { call() }
            assertTrue(error.message!!.contains("MockEconomyService"))
        }
        assertEquals(100.0, economy.getBalance(testPlayer))
    }

    @Test
    fun `a service with the UUID versions withdraws from offline players`() {
        val uuid = testPlayer.uniqueId
        val offline: EconomyService = OfflineEconomyService(mutableMapOf(uuid to 100.0))

        assertTrue(offline.hasEnough(uuid, 100.0))
        assertTrue(offline.withdraw(uuid, 30.0))
        assertFalse(offline.withdraw(uuid, 70.01))
        assertEquals(70.0, offline.getBalance(uuid))
    }
}
