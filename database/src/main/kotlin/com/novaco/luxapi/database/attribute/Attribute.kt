package com.novaco.luxapi.database.attribute

import com.google.gson.GsonBuilder
import com.google.gson.InstanceCreator
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.data.DataStore
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.database.DatabaseTasks
import org.slf4j.LoggerFactory
import java.lang.reflect.Type
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Saved data of type [T], one value per key [K]. Create one with [Attributes.player] or
 * [Attributes.shared].
 *
 * Values of online players stay in memory. Change them on the main thread; changes are saved when
 * the player leaves, at every auto save, and when the server stops.
 */
class Attribute<K : Any, T : Any> internal constructor(
    val id: String,
    type: Type,
    migrations: List<AttributeMigration>,
    private val default: () -> T,
    private val keyOf: (LuxPlayer) -> K?
) {

    private inner class Entry {
        @Volatile
        var value: T? = null

        @Volatile
        var savedJson: String? = null

        @Volatile
        var ready: CompletableFuture<T>? = null

        var uses = 0
        var isStored = false
        var hasOwner = false
    }

    private val logger = LoggerFactory.getLogger(Attribute::class.java)
    private val migrator = AttributeMigrator(migrations)
    private val valueType: Type = TypeToken.get(type).type
    private val gson = GsonBuilder()
        .disableHtmlEscaping()
        .serializeNulls()
        .serializeSpecialFloatingPointValues()
        .enableComplexMapKeySerialization()
        .apply {
            val rawType = TypeToken.get(type).rawType
            val isContainer = Map::class.java.isAssignableFrom(rawType) || Collection::class.java.isAssignableFrom(rawType)
            if (!isContainer) registerTypeAdapter(valueType, InstanceCreator { default() })
        }
        .create()

    private val entries = ConcurrentHashMap<String, Entry>()
    private val keyByPlayer = ConcurrentHashMap<UUID, String>()
    private val loadListeners = CopyOnWriteArrayList<(LuxPlayer, T) -> Unit>()

    /**
     * Gets the value belonging to [player].
     *
     * @return The value, or null while it is still loading, if loading failed, or if the player has no key.
     */
    operator fun get(player: LuxPlayer): T? = keyByPlayer[player.uniqueId]?.let { entries[it]?.value }

    /**
     * Gets the value for [key] if an online player is using it. For anyone else use [read] or [edit].
     */
    operator fun get(key: K): T? = entries[key.toString()]?.value

    /**
     * Runs [listener] on the main thread each time a player joins and their value is ready.
     */
    fun onLoad(listener: (player: LuxPlayer, value: T) -> Unit): Attribute<K, T> {
        loadListeners.add(listener)
        return this
    }

    /**
     * Changes the value for [key] and saves it right away, whether or not the player is online.
     * [change] runs on the main thread. If it throws, the value stays as it was.
     *
     * @return Completes on the main thread with the new value once it is saved, or fails if the
     *   value could not be loaded, changed or saved.
     */
    fun edit(key: K, change: T.() -> Unit): CompletableFuture<T> = use(key) { name, entry, value ->
        val before = encode(value)
        var changed = false
        try {
            value.change()
            changed = true
        } finally {
            if (!changed) entry.value = decode(before).first
        }
        save(name, entry).thenApply { value }
    }

    /**
     * Reads the value for [key], whether or not the player is online. Use [edit] to change it.
     *
     * @return Completes on the main thread with the value, which is the default if nothing was
     *   saved yet, or fails if it could not be loaded.
     */
    fun read(key: K): CompletableFuture<T> = use(key) { _, _, value -> CompletableFuture.completedFuture(value) }

    /**
     * Looks up the key of [player] again and loads the matching value, e.g. after they changed
     * guild. Also retries a value that failed to load. Takes effect on the next tick.
     */
    fun refresh(player: LuxPlayer) {
        DatabaseTasks.main.execute {
            if (PersistentAttributes.isOnline(player)) {
                val name = keyOf(player)?.toString()
                val isCurrent = name != null && name == keyByPlayer[player.uniqueId] &&
                    entries[name]?.ready?.isCompletedExceptionally == false
                if (!isCurrent) hold(player, name)
            }
        }
    }

    /**
     * Loads the value of a player who joined.
     */
    internal fun join(player: LuxPlayer) = hold(player, keyOf(player)?.toString())

    /**
     * Saves and lets go of the value of a player who left.
     */
    internal fun leave(player: UUID) {
        keyByPlayer.remove(player)?.let(::close)
    }

    /**
     * Saves every loaded value that changed.
     */
    internal fun saveAll() = entries.forEach { (name, entry) -> save(name, entry) }

    /**
     * Saves and lets go of the values of all players.
     */
    internal fun leaveAll() = keyByPlayer.keys.forEach(::leave)

    private fun hold(player: LuxPlayer, name: String?) {
        if (name == null) return leave(player.uniqueId)

        val entry = open(name)
        entry.hasOwner = true
        keyByPlayer.put(player.uniqueId, name)?.let(::close)
        entry.ready?.thenAcceptAsync({ notifyLoaded(player, name, entry) }, DatabaseTasks.main)
    }

    private fun notifyLoaded(player: LuxPlayer, name: String, entry: Entry) {
        if (keyByPlayer[player.uniqueId] != name || entries[name] !== entry) return
        for (listener in loadListeners) {
            try {
                entry.value?.let { listener(player, it) }
            } catch (e: RuntimeException) {
                logger.error("A load listener of attribute '{}' failed for {}", id, name, e)
            }
        }
    }

    private fun <R> use(key: K, action: (String, Entry, T) -> CompletableFuture<R>): CompletableFuture<R> {
        val name = key.toString()
        val result = CompletableFuture.supplyAsync({ open(name) }, DatabaseTasks.main).thenCompose { entry ->
            entry.ready!!
                .thenComposeAsync({ action(name, entry, entry.value ?: it) }, DatabaseTasks.main)
                .whenCompleteAsync({ _, _ -> close(name) }, DatabaseTasks.main)
        }
        return DatabaseTasks.track(result)
    }

    private fun open(name: String): Entry {
        val entry = entries.getOrPut(name) { Entry() }
        entry.uses++
        if (entry.ready?.isCompletedExceptionally != false) entry.ready = load(name, entry)
        return entry
    }

    private fun close(name: String) {
        val entry = entries[name] ?: return
        if (--entry.uses == 0) {
            entries.remove(name)
            save(name, entry)
        }
    }

    private fun load(name: String, entry: Entry): CompletableFuture<T> {
        val store = LuxAPI.getService<DataStore>()
        val stored = store?.load(id, name)
            ?: CompletableFuture.failedFuture(IllegalStateException("No DataStore is registered. Call LuxDatabase.init first."))
        val loaded = stored.thenApplyAsync({ json ->
            val (value, isUpgraded) = if (json == null) default() to false else decode(json)
            entry.isStored = json != null
            entry.savedJson = if (isUpgraded) null else encode(value)
            entry.value = value
            value
        }, DatabaseTasks.main)
        loaded.whenComplete { _, error ->
            if (error != null) logger.error("Could not load attribute '{}' for {}. Nothing will be saved over it", id, name, error)
        }
        return DatabaseTasks.track(loaded)
    }

    private fun save(name: String, entry: Entry): CompletableFuture<Void> {
        val value = entry.value ?: return CompletableFuture.completedFuture(null)
        val json = try {
            encode(value)
        } catch (e: RuntimeException) {
            logger.error("Could not turn attribute '{}' for {} into JSON", id, name, e)
            return CompletableFuture.failedFuture(e)
        }
        val isSaved = json == entry.savedJson && (entry.isStored || !entry.hasOwner)
        val store = LuxAPI.getService<DataStore>()
        if (isSaved) return CompletableFuture.completedFuture(null)
        if (store == null) return CompletableFuture.failedFuture(IllegalStateException("No DataStore is registered."))

        entry.savedJson = json
        entry.isStored = true
        val saved = store.save(id, name, json).whenComplete { _, error ->
            if (error != null) {
                entry.savedJson = null
                logger.error("Could not save attribute '{}' for {}", id, name, error)
            }
        }
        return DatabaseTasks.track(saved)
    }

    /**
     * Fails if this attribute has upgrade steps but its default value is not stored as a JSON object.
     */
    internal fun requireUpgradable() {
        if (migrator.hasSteps) encode(default())
    }

    private fun encode(value: T): String {
        if (!migrator.hasSteps) return gson.toJson(value, valueType)
        val root = requireObject(gson.toJsonTree(value, valueType))
        migrator.writeVersion(root)
        return gson.toJson(root)
    }

    /**
     * @return The value, and whether upgrade steps changed it.
     */
    private fun decode(json: String): Pair<T, Boolean> {
        if (!migrator.hasSteps && !migrator.mayHaveVersion(json)) return notEmpty(gson.fromJson<T>(json, valueType)) to false

        val root = JsonParser.parseString(json)
        val isUpgraded = (migrator.hasSteps || root is JsonObject) && migrator.upgrade(requireObject(root))
        return notEmpty(gson.fromJson<T>(root, valueType)) to isUpgraded
    }

    private fun notEmpty(value: T?): T = value ?: throw JsonParseException("The stored value is empty")

    private fun requireObject(json: JsonElement): JsonObject = json as? JsonObject
        ?: throw JsonParseException("Attribute '$id' has migrations, so its value must be stored as a JSON object, not as a list or a single value")
}
