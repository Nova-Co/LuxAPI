package com.novaco.luxapi.commons.player

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.command.injector.impl.OfflinePlayerInjector
import com.novaco.luxapi.commons.command.injector.impl.PlayerInjector
import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.event.player.PlayerJoinEvent
import com.novaco.luxapi.commons.service.ServiceManager
import com.novaco.luxapi.testing.FakeLuxPlayer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.UUID

class PlayerLookupWiringTest {

    private class Players(vararg val online: LuxPlayer) : PlayerManager {
        override fun getPlayer(name: String) = online.find { it.name == name }
        override fun getPlayer(uuid: UUID) = online.find { it.uniqueId == uuid }
        override fun getOnlinePlayers() = online.toList()
    }

    private val ash = FakeLuxPlayer("Ash")

    @BeforeEach
    @AfterEach
    fun reset() {
        ServiceManager.clear()
        EventBus.clear()
    }

    @Test
    fun `a player who joined can be looked up without any setup`() {
        LuxAPI.init()

        EventBus.fire(PlayerJoinEvent(ash))

        val lookup = LuxAPI.getService<PlayerLookupService>()
        assertEquals(ash.uniqueId, lookup?.resolveUuid("ash"))
        assertEquals("Ash", lookup?.resolveName(ash.uniqueId))
    }

    @Test
    fun `init keeps a service that is already registered`() {
        val own = InMemoryPlayerLookupService()
        LuxAPI.registerService<PlayerLookupService>(own)

        LuxAPI.init()

        assertSame(own, LuxAPI.getService<PlayerLookupService>())
    }

    @Test
    fun `joins and commands use a service that replaced the default later`() {
        LuxAPI.init()
        val players = PlayerInjector(Players(ash))
        val offlinePlayers = OfflinePlayerInjector(Players())
        val own = InMemoryPlayerLookupService()
        LuxAPI.registerService<PlayerLookupService>(own)

        players.instantiate(ash, arrayOf("Ash"), 0)
        assertEquals(ash.uniqueId, own.resolveUuid("Ash"))
        assertEquals(ash.uniqueId, offlinePlayers.instantiate(ash, arrayOf("ash"), 0).uniqueId)

        val misty = FakeLuxPlayer("Misty")
        EventBus.fire(PlayerJoinEvent(misty))
        assertEquals(misty.uniqueId, own.resolveUuid("Misty"))
    }

    @Test
    fun `an explicit service wins over the registered one`() {
        LuxAPI.init()
        val own = InMemoryPlayerLookupService()

        PlayerInjector(Players(ash), own).instantiate(ash, arrayOf("Ash"), 0)

        assertEquals(ash.uniqueId, own.resolveUuid("Ash"))
        assertNull(LuxAPI.getService<PlayerLookupService>()!!.resolveUuid("Ash"))
    }
}
