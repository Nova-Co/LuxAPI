package com.novaco.luxapi.commons.economy

import com.novaco.luxapi.commons.math.Vector3D
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.player.PlayerManager
import com.novaco.luxapi.commons.service.ServiceManager
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.UUID

/**
 * A dummy implementation of LuxPlayer used exclusively to pass into the EconomyService methods.
 * It fulfills all the abstract properties and methods required by the LuxPlayer interface.
 */
class DummyEconomyPlayer(override val uniqueId: UUID) : LuxPlayer {

    // --- CommandSender Properties & Methods ---
    override val name: String = "TestInvestor"
    override fun sendMessage(message: String) {}
    override fun hasPermission(permission: String): Boolean = true
    override fun isPlayer(): Boolean = true

    // --- LuxPlayer Properties & Methods ---
    override val handle: Any = Any() // Just a dummy object to satisfy the 'Any' requirement
    override val locale: String = "en_us"
    override val position: Vector3D = Vector3D(0.0, 0.0, 0.0)

    override fun sendTitle(title: String, subtitle: String) {
        // Dummy implementation: Do nothing during tests
    }

    override fun kick(reason: String) {
        // Dummy implementation: Do nothing during tests
    }

    // Note: The metadata methods (setMetadata, getMetadata, etc.) do not need to be
    // overridden here because you brilliantly provided default implementations inside the interface!
}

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
    private lateinit var testPlayer: DummyEconomyPlayer

    @BeforeEach
    fun setup() {
        economy = MockEconomyService()
        testPlayer = DummyEconomyPlayer(UUID.randomUUID())
    }

    @AfterEach
    fun tearDown() = ServiceManager.unregister(PlayerManager::class.java)

    @Test
    fun `test initial balance is zero`() {
        assertEquals(0.0, economy.getBalance(testPlayer), "Default balance should be 0.0")
    }

    @Test
    fun `test deposit functionality using UUID`() {
        val success = economy.deposit(testPlayer.uniqueId, 500.0)

        assertTrue(success, "Deposit should be successful")
        assertEquals(500.0, economy.getBalance(testPlayer), "Balance should reflect the deposited amount")
    }

    @Test
    fun `test withdraw functionality and bounds checking`() {
        economy.deposit(testPlayer.uniqueId, 1000.0)

        val withdrawSuccess = economy.withdraw(testPlayer, 400.0)
        assertTrue(withdrawSuccess, "Withdrawal should succeed when having sufficient funds")
        assertEquals(600.0, economy.getBalance(testPlayer), "Balance should be deducted correctly")

        val overdrawSuccess = economy.withdraw(testPlayer, 1000.0)
        assertFalse(overdrawSuccess, "Withdrawal should fail when attempting to overdraw")
        assertEquals(600.0, economy.getBalance(testPlayer), "Balance should remain unchanged after a failed withdrawal")
    }

    @Test
    fun `test hasEnough verification`() {
        economy.deposit(testPlayer.uniqueId, 250.0)

        assertTrue(economy.hasEnough(testPlayer, 200.0), "hasEnough should return true if balance is greater than the amount")
        assertTrue(economy.hasEnough(testPlayer, 250.0), "hasEnough should return true if balance is exactly equal to the amount")
        assertFalse(economy.hasEnough(testPlayer, 300.0), "hasEnough should return false if balance is lower than the amount")
    }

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
