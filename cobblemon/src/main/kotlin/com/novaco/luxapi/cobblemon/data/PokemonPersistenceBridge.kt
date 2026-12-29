package com.novaco.luxapi.cobblemon.data

import com.cobblemon.mod.common.pokemon.Pokemon
import com.novaco.luxapi.cobblemon.serialization.toBase64String
import com.novaco.luxapi.cobblemon.serialization.toPokemon
import com.novaco.luxapi.commons.data.DataStore
import com.novaco.luxapi.commons.service.ServiceManager
import java.util.UUID
import java.util.concurrent.CompletableFuture
import org.slf4j.LoggerFactory

/**
 * Reads and writes persistent metadata on a Pokemon, and saves whole Pokemon to the registered [DataStore].
 */
object PokemonPersistenceBridge {

    private val logger = LoggerFactory.getLogger(PokemonPersistenceBridge::class.java)

    private const val NAMESPACE = "luxapi:pokemon"

    /**
     * Whether something is stored on [pokemon] under [key].
     */
    fun hasKey(pokemon: Pokemon, key: String): Boolean = pokemon.persistentData.contains(key)

    /**
     * Removes the value stored under [key], if any.
     */
    fun remove(pokemon: Pokemon, key: String) { pokemon.persistentData.remove(key) }

    /**
     * Stores a text on [pokemon] under [key]. It is saved together with the Pokemon.
     */
    fun setString(pokemon: Pokemon, key: String, value: String) { pokemon.persistentData.putString(key, value) }

    /**
     * Reads a text stored with [setString].
     *
     * @return The stored value, or null if [key] was never set.
     */
    fun getString(pokemon: Pokemon, key: String): String? = if (!hasKey(pokemon, key)) null else pokemon.persistentData.getString(key)

    /**
     * Stores a whole number on [pokemon] under [key]. It is saved together with the Pokemon.
     */
    fun setInt(pokemon: Pokemon, key: String, value: Int) { pokemon.persistentData.putInt(key, value) }

    /**
     * Reads a whole number stored with [setInt].
     *
     * @return The stored value, or null if [key] was never set.
     */
    fun getInt(pokemon: Pokemon, key: String): Int? = if (!hasKey(pokemon, key)) null else pokemon.persistentData.getInt(key)

    /**
     * Stores a boolean on [pokemon] under [key]. It is saved together with the Pokemon.
     */
    fun setBoolean(pokemon: Pokemon, key: String, value: Boolean) { pokemon.persistentData.putBoolean(key, value) }

    /**
     * Reads a boolean stored with [setBoolean].
     *
     * @return The stored value, or null if [key] was never set.
     */
    fun getBooleanOrNull(pokemon: Pokemon, key: String): Boolean? = if (!hasKey(pokemon, key)) null else pokemon.persistentData.getBoolean(key)

    /**
     * Reads a boolean, and returns false if [key] was never set. [getBooleanOrNull] tells the two apart.
     */
    @Deprecated("Cannot tell false from not set.", ReplaceWith("getBooleanOrNull(pokemon, key) ?: false"))
    fun getBoolean(pokemon: Pokemon, key: String): Boolean = getBooleanOrNull(pokemon, key) ?: false

    /**
     * Saves a Pokemon through the registered [DataStore], e.g. the one from the `database` module.
     * Call this on the main thread: the Pokemon is copied right away, only the storage runs in the background.
     *
     * @param ownerUuid The owner of the Pokemon.
     * @param pokemonId The UUID to store the Pokemon under.
     * @param pokemon The Pokemon to save.
     * @return Completes with true once saved, or false if there is no storage or saving failed.
     */
    fun save(ownerUuid: UUID, pokemonId: UUID, pokemon: Pokemon): CompletableFuture<Boolean> {
        val store = findStore() ?: return CompletableFuture.completedFuture(false)
        val payload = try {
            pokemon.toBase64String()
        } catch (e: IllegalStateException) {
            logger.error("Could not serialize Pokemon {}", pokemonId, e)
            return CompletableFuture.completedFuture(false)
        }
        return store.save(NAMESPACE, "$ownerUuid/$pokemonId", payload).handle { _, error ->
            if (error != null) logger.error("Could not save Pokemon {}", pokemonId, error)
            error == null
        }
    }

    /**
     * Loads a Pokemon saved with [save].
     *
     * @param ownerUuid The owner of the Pokemon.
     * @param pokemonId The UUID the Pokemon was stored under.
     * @return Completes on a background thread with the Pokemon, or null if there is none or loading failed.
     */
    fun load(ownerUuid: UUID, pokemonId: UUID): CompletableFuture<Pokemon?> {
        val store = findStore() ?: return CompletableFuture.completedFuture(null)
        return store.load(NAMESPACE, "$ownerUuid/$pokemonId")
            .thenApplyAsync { it?.toPokemon() }
            .exceptionally { error ->
                logger.error("Could not load Pokemon {}", pokemonId, error)
                null
            }
    }

    /**
     * Old name of [save].
     */
    @Deprecated("Renamed to save.", ReplaceWith("save(playerUuid, pokemon, pokemonInstance)"))
    fun saveToDatabaseAsync(playerUuid: UUID, pokemon: UUID, pokemonInstance: Pokemon): CompletableFuture<Boolean> =
        save(playerUuid, pokemon, pokemonInstance)

    /**
     * Old name of [load].
     */
    @Deprecated("Renamed to load.", ReplaceWith("load(playerUuid, pokemon)"))
    fun loadFromDatabaseAsync(playerUuid: UUID, pokemon: UUID): CompletableFuture<Pokemon?> = load(playerUuid, pokemon)

    private fun findStore(): DataStore? {
        val store = ServiceManager.get(DataStore::class.java)
        if (store == null) logger.warn("No DataStore is registered, so Pokemon cannot be saved or loaded. Add the database module and call LuxDatabase.init.")
        return store
    }
}

/**
 * Stores a text on this Pokemon under [key]. It is saved together with the Pokemon.
 */
fun Pokemon.setMetadata(key: String, value: String) { PokemonPersistenceBridge.setString(this, key, value) }

/**
 * Reads a text stored with [setMetadata]. Returns null if [key] was never set.
 */
fun Pokemon.getMetadataString(key: String): String? = PokemonPersistenceBridge.getString(this, key)

/**
 * Whether something is stored on this Pokemon under [key].
 */
fun Pokemon.hasMetadata(key: String): Boolean = PokemonPersistenceBridge.hasKey(this, key)