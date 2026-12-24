package com.novaco.luxapi.commons.command.tab

import com.novaco.luxapi.commons.command.injector.impl.DummyCommandPlayer
import com.novaco.luxapi.commons.command.injector.impl.DummyCommandSender
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.player.PlayerManager
import com.novaco.luxapi.commons.service.ServiceManager
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.UUID

class OtherPlayersTest {

    private val steve = DummyCommandPlayer(UUID.randomUUID(), "Steve")
    private val alex = DummyCommandPlayer(UUID.randomUUID(), "Alex")

    @BeforeEach
    fun setup() {
        ServiceManager.register(PlayerManager::class.java, object : PlayerManager {
            override fun getPlayer(name: String): LuxPlayer? = null
            override fun getPlayer(uuid: UUID): LuxPlayer? = null
            override fun getOnlinePlayers(): List<LuxPlayer> = listOf(steve, alex)
        })
    }

    @AfterEach
    fun tearDown() {
        ServiceManager.unregister(PlayerManager::class.java)
    }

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
