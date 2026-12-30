package com.novaco.luxapi.database.attribute

import com.google.gson.JsonParseException
import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.scheduler.LuxTask
import org.slf4j.LoggerFactory
import java.lang.reflect.Type
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.javaType
import kotlin.reflect.typeOf

/**
 * Saves plain Kotlin classes for players and groups, without SQL.
 *
 * ```kotlin
 * data class Wallet(var coins: Long = 0)
 *
 * val wallets = Attributes.player("mymod:wallet") { Wallet() }
 *
 * wallets[player]?.let { it.coins += 50 }
 * wallets.edit(offlineUuid) { coins += 100 }
 * ```
 *
 * Values are stored as JSON, so use simple fields: numbers, text, `UUID`, lists, maps and other
 * plain classes. Fields you add later start with their default. For any other change to the class,
 * such as a renamed field, pass upgrade steps:
 *
 * ```kotlin
 * val wallets = Attributes.player("mymod:wallet", listOf(
 *     AttributeMigration(1, "rename coins") { json -> json.add("balance", json.remove("coins")) }
 * )) { Wallet() }
 * ```
 */
object Attributes {

    private const val MAX_ID_LENGTH = 128

    private val logger = LoggerFactory.getLogger(Attributes::class.java)
    private val registered = ConcurrentHashMap<String, Attribute<*, *>>()
    private var autoSaveTask: LuxTask? = null

    /**
     * Ticks between auto saves of changed values. Defaults to 5 minutes; 0 turns auto save off.
     */
    var autoSaveTicks: Long = 6000
        set(value) {
            field = value
            if (autoSaveTask != null) {
                stopAutoSave()
                startAutoSave()
            }
        }

    /**
     * Registers data that every player has their own copy of.
     *
     * @param id Unique name the data is stored under, e.g. `"mymod:wallet"`. Do not change it later.
     * @param default Creates the value of a player who has none yet.
     */
    @OptIn(ExperimentalStdlibApi::class)
    inline fun <reified T : Any> player(id: String, noinline default: () -> T): Attribute<UUID, T> =
        register(id, typeOf<T>().javaType, default) { it.uniqueId }

    /**
     * Registers data that every player has their own copy of, with steps that upgrade older data.
     * An older value is upgraded when it loads, and data of a newer version does not load.
     *
     * @param id Unique name the data is stored under, e.g. `"mymod:wallet"`. Do not change it later.
     * @param migrations The upgrade steps in any order. Keep old ones, and never remove all of them.
     * @param default Creates the value of a player who has none yet. Also called once right away.
     * @throws IllegalArgumentException If two steps have the same version, or [T] is not stored as
     *   a JSON object: a list, a single value, or a map with keys other than text, numbers and enums.
     */
    @OptIn(ExperimentalStdlibApi::class)
    inline fun <reified T : Any> player(
        id: String,
        migrations: List<AttributeMigration>,
        noinline default: () -> T
    ): Attribute<UUID, T> = register(id, typeOf<T>().javaType, migrations, default) { it.uniqueId }

    /**
     * Registers data that several players share, e.g. one value per guild. It is loaded while at
     * least one of its players is online.
     *
     * @param id Unique name the data is stored under, e.g. `"mymod:guild"`. Do not change it later.
     * @param keyOf Finds the key of a player, or null if they have none. Call [Attribute.refresh]
     *   when it changes. Keys are stored as text, so use a `String`, `UUID` or number.
     * @param default Creates the value of a key that has none yet.
     */
    @OptIn(ExperimentalStdlibApi::class)
    inline fun <K : Any, reified T : Any> shared(
        id: String,
        noinline keyOf: (LuxPlayer) -> K?,
        noinline default: () -> T
    ): Attribute<K, T> = register(id, typeOf<T>().javaType, default, keyOf)

    /**
     * Registers data that several players share, with steps that upgrade older data.
     * An older value is upgraded when it loads, and data of a newer version does not load.
     *
     * @param id Unique name the data is stored under, e.g. `"mymod:guild"`. Do not change it later.
     * @param keyOf Finds the key of a player, or null if they have none. Call [Attribute.refresh]
     *   when it changes. Keys are stored as text, so use a `String`, `UUID` or number.
     * @param migrations The upgrade steps in any order. Keep old ones, and never remove all of them.
     * @param default Creates the value of a key that has none yet. Also called once right away.
     * @throws IllegalArgumentException If two steps have the same version, or [T] is not stored as
     *   a JSON object: a list, a single value, or a map with keys other than text, numbers and enums.
     */
    @OptIn(ExperimentalStdlibApi::class)
    inline fun <K : Any, reified T : Any> shared(
        id: String,
        noinline keyOf: (LuxPlayer) -> K?,
        migrations: List<AttributeMigration>,
        noinline default: () -> T
    ): Attribute<K, T> = register(id, typeOf<T>().javaType, migrations, default, keyOf)

    /**
     * Adds an attribute without upgrade steps. Mods that are already compiled call this.
     */
    @PublishedApi
    internal fun <K : Any, T : Any> register(
        id: String,
        type: Type,
        default: () -> T,
        keyOf: (LuxPlayer) -> K?
    ): Attribute<K, T> = register(id, type, emptyList(), default, keyOf)

    /**
     * Adds an attribute and loads it for players who are already online.
     */
    @PublishedApi
    internal fun <K : Any, T : Any> register(
        id: String,
        type: Type,
        migrations: List<AttributeMigration>,
        default: () -> T,
        keyOf: (LuxPlayer) -> K?
    ): Attribute<K, T> {
        require(id.isNotBlank() && id.length <= MAX_ID_LENGTH) { "Attribute id must have 1 to $MAX_ID_LENGTH characters: '$id'" }
        val attribute = Attribute(id, type, migrations, default, keyOf)
        try {
            attribute.requireUpgradable()
        } catch (e: JsonParseException) {
            throw IllegalArgumentException(e.message, e)
        }
        require(registered.putIfAbsent(id, attribute) == null) { "Attribute '$id' is already registered" }

        PersistentAttributes.onlinePlayers().forEach(attribute::refresh)
        return attribute
    }

    /**
     * Loads every attribute of a player who joined.
     */
    internal fun join(player: LuxPlayer) {
        for (attribute in registered.values) {
            try {
                attribute.join(player)
            } catch (e: RuntimeException) {
                logger.error("Could not find the key of {} for attribute '{}'", player.uniqueId, attribute.id, e)
            }
        }
        if (autoSaveTask == null && registered.isNotEmpty()) startAutoSave()
    }

    /**
     * Saves every attribute of a player who left.
     */
    internal fun leave(player: UUID) = registered.values.forEach { it.leave(player) }

    /**
     * Saves every loaded value that changed.
     */
    internal fun saveAll() = registered.values.forEach { it.saveAll() }

    /**
     * Saves everything and lets go of all players.
     */
    internal fun stop() {
        stopAutoSave()
        registered.values.forEach { it.leaveAll() }
    }

    /**
     * Forgets all registered attributes. Test-only.
     */
    internal fun clear() = registered.clear()

    private fun startAutoSave() {
        if (autoSaveTicks > 0) {
            autoSaveTask = LuxAPI.getScheduler().runRepeating(autoSaveTicks, autoSaveTicks, Runnable { saveAll() })
        }
    }

    private fun stopAutoSave() {
        autoSaveTask?.cancel()
        autoSaveTask = null
    }
}
