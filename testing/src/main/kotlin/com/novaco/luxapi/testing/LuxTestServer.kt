package com.novaco.luxapi.testing

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.command.sender.CommandSender
import com.novaco.luxapi.commons.data.DataStore
import com.novaco.luxapi.commons.economy.EconomyService
import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.event.LuxEvent
import com.novaco.luxapi.commons.event.player.PlayerJoinEvent
import com.novaco.luxapi.commons.event.player.PlayerQuitEvent
import com.novaco.luxapi.commons.event.server.ServerStopEvent
import com.novaco.luxapi.commons.permission.PermissionChecker
import com.novaco.luxapi.commons.player.InMemoryPlayerLookupService
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.player.PlayerLookupService
import com.novaco.luxapi.commons.player.PlayerManager
import com.novaco.luxapi.commons.service.ServiceManager
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

/**
 * A fake server for unit tests. While it is open, `LuxAPI`, `PlayerManager`, `ServiceManager` and
 * `EventBus` work as they do on a real server.
 *
 * ```kotlin
 * LuxTestServer().use { server ->
 *     val ash = server.join("Ash", permissions = setOf("shop.use"))
 *     daily.claim(ash)
 *     server.scheduler.tick(100)
 *     assertEquals(listOf("Come back tomorrow!"), ash.messages)
 * }
 * ```
 *
 * Opening and closing remove every registered service and event listener, so register your own after
 * opening the server. To replace one of the fakes, call `ServiceManager.register`.
 *
 * @throws IllegalStateException If another server is still open.
 */
class LuxTestServer : AutoCloseable {

    /**
     * The scheduler of this server. Nothing runs until the test calls [ManualScheduler.tick].
     */
    val scheduler: ManualScheduler = ManualScheduler()

    /**
     * The balances of all players.
     */
    val economy: InMemoryEconomyService = InMemoryEconomyService()

    /**
     * Where `Attributes` and other modules store their data.
     */
    val dataStore: InMemoryDataStore = InMemoryDataStore()

    private val online = CopyOnWriteArrayList<FakeLuxPlayer>()
    private val leaving: MutableSet<FakeLuxPlayer> = ConcurrentHashMap.newKeySet()
    private val knownPlayers = ConcurrentHashMap<String, UUID>()
    private val closed = AtomicBoolean()
    private val schedulerBefore = LuxAPI.schedulerProvider
    private val guiBefore = LuxAPI.guiProvider
    private val paginatedGuiBefore = LuxAPI.paginatedGuiProvider

    /**
     * The players who are online, in the order they joined.
     */
    val players: List<FakeLuxPlayer> get() = online.toList()

    init {
        check(isOneOpen.compareAndSet(false, true)) {
            "Another LuxTestServer is still open. Call close() on it first, or open it with use { }."
        }
        try {
            install()
        } catch (e: Throwable) {
            reset()
            throw e
        }
    }

    /**
     * Lets a player join and fires [PlayerJoinEvent].
     *
     * @param uniqueId Null for the UUID this name had before, or a random one for a new name.
     * @param permissions The only permissions the player has.
     * @throws IllegalArgumentException If the name or UUID is already online.
     */
    @JvmOverloads
    fun join(name: String = "Steve", uniqueId: UUID? = null, permissions: Set<String> = emptySet()): FakeLuxPlayer {
        val uuid = uniqueId ?: knownPlayers[name.lowercase()] ?: UUID.randomUUID()
        return join(FakeLuxPlayer(name, uuid, permissions))
    }

    /**
     * Lets [player] join and fires [PlayerJoinEvent].
     *
     * @return The same player.
     * @throws IllegalArgumentException If the name or UUID is already online.
     */
    fun join(player: FakeLuxPlayer): FakeLuxPlayer {
        requireOpen()
        require(online.none { it.uniqueId == player.uniqueId || it.name.equals(player.name, ignoreCase = true) }) {
            "${player.name} (${player.uniqueId}) is already online"
        }
        knownPlayers[player.name.lowercase()] = player.uniqueId
        ServiceManager.get(PlayerLookupService::class.java)?.record(player.uniqueId, player.name)

        player.isOnline = true
        player.onKick = { leave(player) }
        online += player
        EventBus.fire(PlayerJoinEvent(player))
        return player
    }

    /**
     * Lets [player] leave: closes their screen, fires [PlayerQuitEvent] and then removes them. A kick
     * does the same.
     *
     * @throws IllegalArgumentException If the player is not online.
     */
    fun quit(player: FakeLuxPlayer) {
        requireOpen()
        require(player in online) { "${player.name} is not online" }
        leave(player)
    }

    /**
     * Records events of exactly the class [type] from now on, not of subclasses.
     *
     * @return A list that grows with every event.
     */
    fun <T : LuxEvent> record(type: Class<T>): List<T> {
        requireOpen()
        val events = CopyOnWriteArrayList<T>()
        EventBus.subscribe(type) { events += it }
        return events
    }

    /**
     * Records events of exactly the class [T] from now on, not of subclasses.
     *
     * @return A list that grows with every event.
     */
    inline fun <reified T : LuxEvent> record(): List<T> = record(T::class.java)

    /**
     * Stops the server: every player quits, [ServerStopEvent] fires, all tasks are cancelled, and
     * every service and listener is removed. Safe to call twice.
     */
    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        val quits = players.map { player -> { leave(player) } }
        runAll(quits + listOf({ EventBus.fire(ServerStopEvent()) }, scheduler::cancelAll, ::reset))
    }

    private fun install() {
        ServiceManager.clear()
        EventBus.clear()
        LuxAPI.init()
        LuxAPI.schedulerProvider = { scheduler }
        LuxAPI.guiProvider = { FakeGuiBuilder() }
        LuxAPI.paginatedGuiProvider = { FakePaginatedGuiBuilder() }
        ServiceManager.register(PlayerManager::class.java, OnlinePlayers())
        ServiceManager.register(PlayerLookupService::class.java, InMemoryPlayerLookupService())
        ServiceManager.register(PermissionChecker::class.java, SenderPermissions)
        ServiceManager.register(EconomyService::class.java, economy)
        ServiceManager.register(DataStore::class.java, dataStore)
    }

    private fun reset() {
        ServiceManager.clear()
        EventBus.clear()
        LuxAPI.schedulerProvider = schedulerBefore
        LuxAPI.guiProvider = guiBefore
        LuxAPI.paginatedGuiProvider = paginatedGuiBefore
        isOneOpen.set(false)
    }

    private fun leave(player: FakeLuxPlayer) {
        if (!leaving.add(player)) return
        try {
            player.closeInventory()
        } finally {
            EventBus.fire(PlayerQuitEvent(player))
            online -= player
            player.isOnline = false
            player.onKick = null
            leaving -= player
        }
    }

    private fun requireOpen() = check(!closed.get()) { "This LuxTestServer is closed" }

    private inner class OnlinePlayers : PlayerManager {
        override fun getPlayer(name: String): LuxPlayer? = online.find { it.name.equals(name, ignoreCase = true) }
        override fun getPlayer(uuid: UUID): LuxPlayer? = online.find { it.uniqueId == uuid }
        override fun getOnlinePlayers(): List<LuxPlayer> = players
    }

    private object SenderPermissions : PermissionChecker {
        override fun has(sender: CommandSender, node: String): Boolean = sender.hasPermission(node)
    }

    private companion object {
        val isOneOpen = AtomicBoolean()
    }
}
