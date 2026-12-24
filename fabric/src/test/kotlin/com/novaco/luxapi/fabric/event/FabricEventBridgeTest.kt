package com.novaco.luxapi.fabric.event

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
import org.junit.jupiter.api.Disabled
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
    fun onChat(event: PlayerChatEvent) { chatEvent = event }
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
     * Validates that standard chat messages are caught, formatted, and delivered correctly.
     */
    @Test
    @Disabled("Requires a full Fabric Server environment due to intermediary field obfuscation blocking Mockito.")
    fun `test fabric chat event translates formats and broadcasts correctly`() {
        val mockServer = mock<MinecraftServer>()
        val mockPlayerList = mock<PlayerList>()
        val mockSender = mock<ServerPlayer>()
        val mockMessage = mock<PlayerChatMessage>()
        val mockChatParams = mock<ChatType.Bound>()

        whenever(mockSender.server).thenReturn(mockServer)
        whenever(mockServer.playerList).thenReturn(mockPlayerList)
        whenever(mockSender.scoreboardName).thenReturn("Hero")
        whenever(mockMessage.signedContent()).thenReturn("Hello Server!")

        val isVanillaBroadcastAllowed = ServerMessageEvents.ALLOW_CHAT_MESSAGE.invoker().allowChatMessage(
            mockMessage, mockSender, mockChatParams
        )

        assertNotNull(testSubscriber.chatEvent)
        assertEquals("Hello Server!", testSubscriber.chatEvent?.message)
        assertFalse(isVanillaBroadcastAllowed)
    }

    /**
     * Ensures that cancelling the cross-platform chat event halts native delivery.
     */
    @Test
    @Disabled("Requires a full Fabric Server environment due to intermediary field obfuscation blocking Mockito.")
    fun `test cancelled lux chat event blocks delivery`() {
        val mockServer = mock<MinecraftServer>()
        val mockPlayerList = mock<PlayerList>()
        val mockSender = mock<ServerPlayer>()
        val mockMessage = mock<PlayerChatMessage>()
        val mockChatParams = mock<ChatType.Bound>()

        whenever(mockSender.server).thenReturn(mockServer)
        whenever(mockServer.playerList).thenReturn(mockPlayerList)
        whenever(mockMessage.signedContent()).thenReturn("Bad Words")

        val cancelSubscriber = object {
            @Subscribe
            fun onChat(event: PlayerChatEvent) {
                event.isCancelled = true
            }
        }
        EventBus.register(cancelSubscriber)

        val isVanillaBroadcastAllowed = ServerMessageEvents.ALLOW_CHAT_MESSAGE.invoker().allowChatMessage(
            mockMessage, mockSender, mockChatParams
        )

        EventBus.unregister(cancelSubscriber)
        assertFalse(isVanillaBroadcastAllowed)
    }
}