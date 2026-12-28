package com.novaco.luxapi.fabric.event

import com.novaco.luxapi.commons.chat.placeholder.DefaultPlayerProvider
import com.novaco.luxapi.commons.chat.placeholder.PlaceholderManager
import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.event.Subscribe
import com.novaco.luxapi.commons.event.player.PlayerChatEvent
import com.novaco.luxapi.commons.event.player.PlayerJoinEvent
import com.novaco.luxapi.commons.event.player.PlayerQuitEvent
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.fabric.LuxFabricInitializer
import com.novaco.luxapi.fabric.player.FabricLuxPlayer
import com.novaco.luxapi.fabric.player.FabricPlayerManager
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents
import net.fabricmc.fabric.api.networking.v1.PacketSender
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.SharedConstants
import net.minecraft.network.chat.ChatType
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.PlayerChatMessage
import net.minecraft.server.Bootstrap
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.network.ServerGamePacketListenerImpl
import net.minecraft.server.players.PlayerList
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
    val quits = mutableListOf<LuxPlayer>()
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
    fun onQuit(event: PlayerQuitEvent) { quits += event.player }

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
 * A server that keeps queued tasks until [runTasks], with a real player manager installed.
 */
private class LiveServer {
    private val tasks = ArrayDeque<Runnable>()
    val server = mock<MinecraftServer>()
    val manager = FabricPlayerManager(server)

    init {
        whenever(server.execute(any())).thenAnswer { tasks.add(it.getArgument(0)) }
        val field = LuxFabricInitializer::class.java.getDeclaredField("playerManager")
        field.isAccessible = true
        field.set(null, manager)
    }

    /**
     * Lets a new native player with this id join and returns their connection.
     */
    fun join(uuid: UUID): ServerGamePacketListenerImpl {
        val player = mock<ServerPlayer>()
        whenever(player.uuid).thenReturn(uuid)
        val handler = mock<ServerGamePacketListenerImpl>()
        ServerGamePacketListenerImpl::class.java.getField("player").set(handler, player)
        ServerPlayConnectionEvents.JOIN.invoker().onPlayReady(handler, mock<PacketSender>(), server)
        return handler
    }

    /**
     * Runs everything that was queued for the server thread.
     */
    fun runTasks() {
        while (tasks.isNotEmpty()) tasks.removeFirst().run()
    }
}

/**
 * Unit tests evaluating the translation of native Fabric events into cross-platform LuxAPI events.
 */
class FabricEventBridgeTest {

    private lateinit var testSubscriber: TestBridgeSubscriber

    companion object {
        /**
         * Initializes the server registries and registers the bridge globally.
         */
        @JvmStatic
        @BeforeAll
        fun initBridge() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
            FabricEventBridge.register()
        }
    }

    /**
     * Sets up the event subscribers and injects a mock PlayerManager.
     */
    @BeforeEach
    fun setup() {
        testSubscriber = TestBridgeSubscriber()
        EventBus.register(testSubscriber)

        val mockManager = mock<FabricPlayerManager>()
        val field = LuxFabricInitializer::class.java.getDeclaredField("playerManager")
        field.isAccessible = true
        field.set(null, mockManager)

        whenever(mockManager.login(any())).thenAnswer { FabricLuxPlayer(it.getArgument(0)) }
        whenever(mockManager.getPlayer(any<UUID>())).thenAnswer {
            val p = mock<ServerPlayer>()
            whenever(p.uuid).thenReturn(it.getArgument(0))
            FabricLuxPlayer(p)
        }
    }

    /**
     * Unregisters the subscriber to ensure a clean slate for the next test.
     */
    @AfterEach
    fun teardown() {
        EventBus.unregister(testSubscriber)
    }

    /**
     * Verifies that the native JOIN event successfully delegates to the cross-platform PlayerJoinEvent.
     */
    @Test
    fun `test fabric join event translates to lux join event`() {
        LiveServer().join(UUID.randomUUID())

        assertTrue(testSubscriber.joinFired)
    }

    /**
     * A disconnect reported from a network thread reaches LuxAPI only when the server thread runs it, once.
     */
    @Test
    fun `test fabric disconnect event becomes a quit event on the server thread`() {
        val live = LiveServer()
        val handler = live.join(UUID.randomUUID())

        ServerPlayConnectionEvents.DISCONNECT.invoker().onPlayDisconnect(handler, live.server)
        assertEquals(0, testSubscriber.quits.size)
        assertEquals(1, live.manager.getTrackedPlayers().size)

        live.runTasks()
        assertEquals(1, testSubscriber.quits.size)
        assertTrue(live.manager.getTrackedPlayers().isEmpty())

        FabricEventBridge.quitAll(live.manager)
        assertEquals(1, testSubscriber.quits.size)
    }

    /**
     * A player who is back before the server thread handled the disconnect quits once and stays tracked.
     */
    @Test
    fun `test rejoining before the quit was handled`() {
        val live = LiveServer()
        val uuid = UUID.randomUUID()
        val handler = live.join(uuid)
        val first = live.manager.getTrackedPlayers().single()

        ServerPlayConnectionEvents.DISCONNECT.invoker().onPlayDisconnect(handler, live.server)
        live.join(uuid)
        live.runTasks()

        assertEquals(listOf(first), testSubscriber.quits)
        assertNotSame(first, live.manager.getTrackedPlayers().single())
    }

    /**
     * Players whose disconnect was never handled still quit when the server stops.
     */
    @Test
    fun `test players left at server stop quit once`() {
        val live = LiveServer()
        val handler = live.join(UUID.randomUUID())
        live.join(UUID.randomUUID())
        ServerPlayConnectionEvents.DISCONNECT.invoker().onPlayDisconnect(handler, live.server)

        FabricEventBridge.quitAll(live.manager)
        live.runTasks()

        assertEquals(2, testSubscriber.quits.size)
        assertTrue(live.manager.getTrackedPlayers().isEmpty())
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
        var block = true
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register { _, _, _ -> !block }

        val allowed = chat.send("Hello") { it.message = "Bye" }
        block = false

        assertFalse(allowed)
        assertEquals(emptyList<String>(), chat.received)
    }

    /**
     * Two players on one server, with everything LuxAPI sends to them recorded in [received].
     */
    private inner class Chat {
        val received = mutableListOf<String>()
        val manager = mock<FabricPlayerManager>()
        val server = mock<MinecraftServer>()
        val ann = player("Ann")
        val bob = player("Bob")

        init {
            val list = mock<PlayerList>()
            whenever(server.playerList).thenReturn(list)
            whenever(list.players).thenReturn(listOf(ann, bob))
            val known = listOf(ann, bob).associate { it.uuid to FabricLuxPlayer(it) }
            whenever(manager.getPlayer(any<UUID>())).thenAnswer { known[it.getArgument(0)] }
            LuxFabricInitializer::class.java.getDeclaredField("playerManager").apply { isAccessible = true }.set(null, manager)
        }

        private fun player(name: String): ServerPlayer {
            val player = mock<ServerPlayer>()
            val uuid = UUID.randomUUID()
            whenever(player.uuid).thenReturn(uuid)
            whenever(player.scoreboardName).thenReturn(name)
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
            return ServerMessageEvents.ALLOW_CHAT_MESSAGE.invoker()
                .allowChatMessage(PlayerChatMessage.system(text), ann, mock<ChatType.Bound>())
        }
    }
}
