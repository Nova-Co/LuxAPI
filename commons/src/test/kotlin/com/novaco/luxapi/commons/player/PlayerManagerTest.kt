package com.novaco.luxapi.commons.player

import com.novaco.luxapi.commons.math.Vector3D
import com.novaco.luxapi.commons.service.ServiceManager
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

class PlayerManagerTest {

    private open class OldPlayer : LuxPlayer {
        override val name = "Steve"
        override val uniqueId: UUID = UUID.randomUUID()
        override val parent: Any = this
        override val locale = "en_us"
        override val position = Vector3D(0.0, 0.0, 0.0)
        override fun sendMessage(message: String) = Unit
        override fun hasPermission(permission: String) = false
        override fun sendTitle(title: String, subtitle: String) = Unit
        override fun kick(reason: String) = Unit
    }

    private class SinglePlayer(val player: LuxPlayer) : PlayerManager {
        override fun getPlayer(name: String) = player.takeIf { it.name == name }
        override fun getPlayer(uuid: UUID) = player.takeIf { it.uniqueId == uuid }
        override fun getOnlinePlayers() = listOf(player)
    }

    @AfterEach
    fun tearDown() = ServiceManager.unregister(PlayerManager::class.java)

    @Test
    fun `finds nobody without a running platform`() {
        ServiceManager.unregister(PlayerManager::class.java)

        assertNull(PlayerManager.getPlayer("Steve"))
        assertNull(PlayerManager.getPlayer(UUID.randomUUID()))
        assertTrue(PlayerManager.getOnlinePlayers().isEmpty())
    }

    @Test
    fun `uses the manager of the running platform`() {
        val steve = OldPlayer()
        ServiceManager.register(PlayerManager::class.java, SinglePlayer(steve))

        assertSame(steve, PlayerManager.getPlayer("Steve"))
        assertSame(steve, PlayerManager.getPlayer(steve.uniqueId))
        assertNull(PlayerManager.getPlayer("Alex"))
        assertEquals(listOf<LuxPlayer>(steve), PlayerManager.getOnlinePlayers())
    }

    @Test
    fun `a player class without the newer functions says what is missing`() {
        val error = assertThrows(UnsupportedOperationException::class.java) { OldPlayer().playSound("minecraft:block.bell.use") }

        assertTrue(error.message!!.contains("playSound"))
    }

    @Test
    fun `teleports to another player`() {
        val target = Location("minecraft:the_nether", 1.0, 2.0, 3.0, 90f, 10f)
        val visited = mutableListOf<Location>()
        val steve = object : OldPlayer() {
            override fun teleport(location: Location) = visited.add(location)
        }
        val alex = object : OldPlayer() {
            override val location = target
        }

        assertTrue(steve.teleport(alex))
        assertEquals(listOf(target), visited)
        assertEquals(Vector3D(1.0, 2.0, 3.0), target.position)
    }
}
