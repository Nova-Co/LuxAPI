package com.novaco.luxapi.database.attribute

import com.novaco.luxapi.commons.event.Subscribe
import com.novaco.luxapi.commons.event.player.PlayerJoinEvent
import com.novaco.luxapi.commons.event.player.PlayerQuitEvent
import com.novaco.luxapi.commons.event.server.ServerStopEvent
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.database.DatabaseTasks
import com.novaco.luxapi.database.LuxDatabase
import org.slf4j.LoggerFactory
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Registers and finds [PersistentAttribute]s, player data that you load and save with your own SQL.
 * It is loaded when a player joins and saved when they leave or the server stops.
 *
 * To save plain Kotlin classes without SQL, use [Attributes].
 */
object PersistentAttributes {

    private const val STOP_TIMEOUT_MILLIS = 10_000L

    private val logger = LoggerFactory.getLogger(PersistentAttributes::class.java)
    private val registeredAttributes = CopyOnWriteArraySet<Class<out PersistentAttribute>>()
    private val activeData = ConcurrentHashMap<UUID, ConcurrentHashMap<Class<*>, PersistentAttribute>>()
    private val online = ConcurrentHashMap<UUID, LuxPlayer>()

    /**
     * Registers a custom PersistentAttribute class into the system and loads it for players who
     * are already online.
     * The class MUST have a primary constructor that takes a single UUID parameter.
     *
     * @param clazz The class type of the attribute to register.
     */
    fun registerAttribute(clazz: Class<out PersistentAttribute>) {
        if (registeredAttributes.add(clazz)) {
            activeData.forEach { (uuid, attributes) -> create(clazz, uuid, attributes) }
        }
    }

    /**
     * Retrieves an attribute for a specific player. It is available right after joining; check
     * [PersistentAttribute.isLoaded] before relying on its data.
     *
     * @param player The target player.
     * @param clazz The class type of the attribute.
     * @return The attribute instance, or null if it isn't registered or the player is offline.
     */
    fun <T : PersistentAttribute> getAttribute(player: LuxPlayer, clazz: Class<T>): T? {
        val playerMap = activeData[player.uniqueId] ?: return null
        val attribute = playerMap[clazz] ?: return null
        return clazz.cast(attribute)
    }

    /**
     * Internal listener triggered when a player joins the server.
     * Instantiates and asynchronously loads all registered attributes for the player.
     */
    @Subscribe
    internal fun onPlayerJoin(event: PlayerJoinEvent) {
        val uuid = event.player.uniqueId
        online[uuid] = event.player

        val playerMap = ConcurrentHashMap<Class<*>, PersistentAttribute>()
        activeData.put(uuid, playerMap)?.let(::release)
        registeredAttributes.forEach { create(it, uuid, playerMap) }
        Attributes.join(event.player)
    }

    /**
     * Internal listener triggered when a player disconnects.
     * Triggers an asynchronous save for all attributes and clears them from memory.
     */
    @Subscribe
    internal fun onPlayerQuit(event: PlayerQuitEvent) {
        val uuid = event.player.uniqueId
        online.remove(uuid)
        activeData.remove(uuid)?.let(::release)
        Attributes.leave(uuid)
    }

    /**
     * Internal listener triggered when the server stops. Saves everything before returning.
     */
    @Subscribe
    internal fun onServerStop(event: ServerStopEvent) {
        if (stop()) LuxDatabase.checkpoint()
    }

    /**
     * Saves everything, lets go of all players, and waits until the database has it.
     *
     * @return False if work was still left after the time limit.
     */
    internal fun stop(): Boolean {
        online.clear()
        activeData.keys.forEach { uuid -> activeData.remove(uuid)?.let(::release) }
        Attributes.stop()
        val finished = DatabaseTasks.finish(STOP_TIMEOUT_MILLIS)
        if (!finished) logger.error("Some player data was not saved within {} seconds", STOP_TIMEOUT_MILLIS / 1000)
        return finished
    }

    /**
     * Starts saving the data of all online players, including [Attributes], without waiting for it
     * to finish.
     * Runs by itself when the server stops, so call it only for extra saves.
     */
    fun saveAllOnline() {
        activeData.values.forEach { playerMap ->
            playerMap.values.forEach { it.saveAsync() }
        }
        Attributes.saveAll()
    }

    /**
     * Whether [player] has joined and not left yet.
     */
    internal fun isOnline(player: LuxPlayer): Boolean = online.containsKey(player.uniqueId)

    /**
     * All players who have joined and not left yet.
     */
    internal fun onlinePlayers(): Collection<LuxPlayer> = online.values

    /**
     * Forgets all registered attribute classes. Test-only.
     */
    internal fun clear() = registeredAttributes.clear()

    private fun create(
        clazz: Class<out PersistentAttribute>,
        uuid: UUID,
        attributes: ConcurrentHashMap<Class<*>, PersistentAttribute>
    ) {
        try {
            val instance = clazz.getDeclaredConstructor(UUID::class.java).newInstance(uuid)
            attributes[clazz] = instance
            instance.loadAsync()
        } catch (e: ReflectiveOperationException) {
            logger.error("Could not create attribute {} for {}. It needs a constructor with a single UUID", clazz.name, uuid, e)
        }
    }

    private fun release(attributes: Map<Class<*>, PersistentAttribute>) =
        attributes.values.forEach { it.disableAutoSave() }
}

/**
 * Reified extension function to easily retrieve a PersistentAttribute from a player.
 *
 * Example usage:
 * val wallet = player.getAttribute<PlayerWallet>()
 *
 * @return The requested PersistentAttribute, or null if not found.
 */
inline fun <reified T : PersistentAttribute> LuxPlayer.getAttribute(): T? {
    return PersistentAttributes.getAttribute(this, T::class.java)
}

/**
 * Old name of [PersistentAttributes].
 */
@Deprecated("Renamed to PersistentAttributes.", ReplaceWith("PersistentAttributes", "com.novaco.luxapi.database.attribute.PersistentAttributes"))
typealias AttributeManager = PersistentAttributes
