package com.novaco.luxapi.neoforge.event

import com.mojang.authlib.GameProfile
import com.novaco.luxapi.commons.chat.placeholder.DefaultPlayerProvider
import com.novaco.luxapi.commons.chat.placeholder.PlaceholderManager
import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.event.Subscribe
import com.novaco.luxapi.commons.event.player.PlayerChatEvent
import com.novaco.luxapi.commons.event.player.PlayerJoinEvent
import com.novaco.luxapi.commons.event.player.PlayerQuitEvent
import com.novaco.luxapi.neoforge.LuxNeoForgeInitializer
import com.novaco.luxapi.neoforge.player.NeoForgeLuxPlayer
import com.novaco.luxapi.neoforge.player.NeoForgePlayerManager
import net.minecraft.SharedConstants
import net.minecraft.network.chat.Component
import net.minecraft.server.Bootstrap
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.players.PlayerList
import net.neoforged.bus.api.BusBuilder
import net.neoforged.neoforge.event.ServerChatEvent
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
import java.util.UUID

/**
 * A dummy listener to intercept and verify events passing through the cross-platform EventBus.
 */
class TestBridgeSubscriber {
    var joinFired = false
    var quitFired = false
    var chatEvent: PlayerChatEvent? = null
    var onChatEdit: (PlayerChatEvent) -> Unit = {}

    /**
     * Intercepts the join event.
     */
    @Subscribe
    fun onJoin(event: PlayerJoinEvent) { joinFired = true }

    /**
     * Intercepts the quit event.
     */
    @Subscribe
    fun onQuit(event: PlayerQuitEvent) { quitFired = true }

    /**
     * Intercepts the chat event.
     */
    @Subscribe
    fun onChat(event: PlayerChatEvent) {
        chatEvent = event
        onChatEdit(event)
    }
}

/**
 * Unit tests evaluating the translation of native NeoForge events into cross-platform LuxAPI events.
 */
class NeoForgeEventBridgeTest {

    private lateinit var testSubscriber: TestBridgeSubscriber

    companion object {
        /**
         * Initializes the server registries.
         */
        @JvmStatic
        @BeforeAll
        fun initBridge() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    /**
     * Sets up the event subscribers and injects a mock PlayerManager.
     */
    @BeforeEach
    fun setup() {
        testSubscriber = TestBridgeSubscriber()
        EventBus.register(testSubscriber)

        val mockManager = mock<NeoForgePlayerManager>()
        val field = LuxNeoForgeInitializer::class.java.getDeclaredField("playerManager")
        field.isAccessible = true
        field.set(null, mockManager)

        whenever(mockManager.login(any())).thenAnswer { NeoForgeLuxPlayer(it.getArgument(0)) }
        whenever(mockManager.getPlayer(any<UUID>())).thenAnswer {
            val p = mock<ServerPlayer>()
            whenever(p.uuid).thenReturn(it.getArgument(0))
            NeoForgeLuxPlayer(p)
        }
    }

    /**
     * Unregisters the subscriber to ensure a clean slate.
     */
    @AfterEach
    fun teardown() {
        EventBus.unregister(testSubscriber)
    }

    /**
     * Verifies that the native JOIN event successfully delegates to the cross-platform PlayerJoinEvent.
     */
    @Test
    fun `test neoforge login event translates to lux join event`() {
        val mockPlayer = mock<ServerPlayer>()
        val mockEvent = mock<PlayerEvent.PlayerLoggedInEvent>()

        whenever(mockEvent.entity).thenReturn(mockPlayer)

        NeoForgeEventBridge.onPlayerJoin(mockEvent)

        assertTrue(testSubscriber.joinFired)
    }

    /**
     * Verifies that the native DISCONNECT event successfully delegates to the cross-platform PlayerQuitEvent.
     */
    @Test
    fun `test neoforge logout event translates to lux quit event`() {
        val mockPlayer = mock<ServerPlayer>()
        val mockEvent = mock<PlayerEvent.PlayerLoggedOutEvent>()

        whenever(mockPlayer.uuid).thenReturn(UUID.randomUUID())
        whenever(mockEvent.entity).thenReturn(mockPlayer)

        NeoForgeEventBridge.onPlayerQuit(mockEvent)

        assertTrue(testSubscriber.quitFired)
    }

    /**
     * Without any change by a listener, chat stays with the server and nothing is sent twice.
     */
    @Test
    fun `chat that no listener changed is left to the server`() {
        val chat = Chat()

        assertTrue(chat.send("Hello"))

        assertEquals("Hello", testSubscriber.chatEvent?.message)
        assertEquals(2, testSubscriber.chatEvent?.recipients?.size)
        assertEquals(emptyList<String>(), chat.received)
    }

    /**
     * A sender that LuxAPI does not track can still chat.
     */
    @Test
    fun `chat from an unknown player is left to the server`() {
        val chat = Chat()
        whenever(chat.manager.getPlayer(any<UUID>())).thenReturn(null)

        assertTrue(chat.send("Hello"))
        assertNull(testSubscriber.chatEvent)
    }

    /**
     * Cancelling the cross-platform event blocks the message for everyone.
     */
    @Test
    fun `cancelled chat reaches nobody`() {
        val chat = Chat()

        assertFalse(chat.send("Hello") { it.isCancelled = true })
        assertEquals(emptyList<String>(), chat.received)
    }

    /**
     * A changed message, format or recipient list is delivered by LuxAPI instead of the server.
     */
    @Test
    fun `changed chat is delivered once by LuxAPI`() {
        val message = Chat()
        assertFalse(message.send("Hello") { it.message = "Bye"; it.format = "%message%!" })
        assertEquals(listOf("Ann: Bye!", "Bob: Bye!"), message.received)

        val recipients = Chat()
        assertFalse(recipients.send("Hello") { event ->
            event.format = "%message%"
            event.recipients.removeIf { it.uniqueId == recipients.bob.uuid }
        })
        assertEquals(listOf("Ann: Hello"), recipients.received)
    }

    /**
     * Changing only the recipients is enough for LuxAPI to take over.
     */
    @Test
    fun `chat with fewer recipients is not sent to the others`() {
        val chat = Chat()

        assertFalse(chat.send("Hello") { event -> event.recipients.removeIf { it.uniqueId == chat.bob.uuid } })
        assertEquals(1, chat.received.size)
        assertTrue(chat.received.single().startsWith("Ann: "))
    }

    /**
     * Player text is shown as typed, even when it looks like a placeholder.
     */
    @Test
    fun `placeholders typed by a player are not resolved`() {
        val chat = Chat()
        PlaceholderManager.register(DefaultPlayerProvider())

        assertFalse(chat.send("%player_uuid%") { it.format = "> %message%" })
        assertEquals(listOf("Ann: > %player_uuid%", "Bob: > %player_uuid%"), chat.received)
    }

    /**
     * A mod that blocks chat still wins when it registered after LuxAPI.
     */
    @Test
    fun `changed chat that another mod blocks reaches nobody`() {
        val chat = Chat()
        testSubscriber.onChatEdit = { it.message = "Bye" }
        val bus = BusBuilder.builder().build()
        bus.register(NeoForgeEventBridge)
        bus.addListener(ServerChatEvent::class.java) { it.isCanceled = true }

        bus.post(ServerChatEvent(chat.ann, "Hello", Component.literal("Hello")))

        assertEquals(emptyList<String>(), chat.received)
    }

    /**
     * Two players on one server, with everything LuxAPI sends to them recorded in [received].
     */
    private inner class Chat {
        val received = mutableListOf<String>()
        val manager = mock<NeoForgePlayerManager>()
        val server = mock<MinecraftServer>()
        val ann = player("Ann")
        val bob = player("Bob")

        init {
            val list = mock<PlayerList>()
            whenever(server.playerList).thenReturn(list)
            whenever(list.players).thenReturn(listOf(ann, bob))
            val known = listOf(ann, bob).associate { it.uuid to NeoForgeLuxPlayer(it) }
            whenever(manager.getPlayer(any<UUID>())).thenAnswer { known[it.getArgument(0)] }
            LuxNeoForgeInitializer::class.java.getDeclaredField("playerManager").apply { isAccessible = true }.set(null, manager)
        }

        private fun player(name: String): ServerPlayer {
            val player = mock<ServerPlayer>()
            val uuid = UUID.randomUUID()
            whenever(player.uuid).thenReturn(uuid)
            whenever(player.scoreboardName).thenReturn(name)
            whenever(player.gameProfile).thenReturn(GameProfile(uuid, name))
            ServerPlayer::class.java.getDeclaredField("server").apply { isAccessible = true }.set(player, server)
            whenever(player.sendSystemMessage(any<Component>())).thenAnswer {
                received += "$name: ${it.getArgument<Component>(0).string}"
                null
            }
            return player
        }

        /**
         * Sends [text] as Ann, lets [change] edit the LuxAPI event, and returns whether the server may deliver it.
         */
        fun send(text: String, change: (PlayerChatEvent) -> Unit = {}): Boolean {
            testSubscriber.onChatEdit = change
            val event = ServerChatEvent(ann, text, Component.literal(text))
            NeoForgeEventBridge.onPlayerChat(event)
            return !event.isCanceled
        }
    }
}
