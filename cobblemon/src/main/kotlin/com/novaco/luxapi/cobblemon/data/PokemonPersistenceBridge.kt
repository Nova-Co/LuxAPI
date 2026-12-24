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

    fun hasKey(pokemon: Pokemon, key: String): Boolean = pokemon.persistentData.contains(key)
    fun remove(pokemon: Pokemon, key: String) { pokemon.persistentData.remove(key) }
    fun setString(pokemon: Pokemon, key: String, value: String) { pokemon.persistentData.putString(key, value) }
    fun getString(pokemon: Pokemon, key: String): String? = if (!hasKey(pokemon, key)) null else pokemon.persistentData.getString(key)
    fun setInt(pokemon: Pokemon, key: String, value: Int) { pokemon.persistentData.putInt(key, value) }
    fun getInt(pokemon: Pokemon, key: String): Int? = if (!hasKey(pokemon, key)) null else pokemon.persistentData.getInt(key)
    fun setBoolean(pokemon: Pokemon, key: String, value: Boolean) { pokemon.persistentData.putBoolean(key, value) }
    fun getBoolean(pokemon: Pokemon, key: String): Boolean = if (!hasKey(pokemon, key)) false else pokemon.persistentData.getBoolean(key)

    /**
     * Saves a Pokemon through the registered [DataStore], e.g. the one from the `database` module.
     * Call this on the main thread: the Pokemon is copied right away, only the storage runs in the background.
     *
     * @param playerUuid The owner of the Pokemon.
     * @param pokemon The UUID to store the Pokemon under.
     * @param pokemonInstance The Pokemon to save.
     * @return Completes with true once saved, or false if there is no storage or saving failed.
     */
    fun saveToDatabaseAsync(playerUuid: UUID, pokemon: UUID, pokemonInstance: Pokemon): CompletableFuture<Boolean> {
        val store = findStore() ?: return CompletableFuture.completedFuture(false)
        val payload = try {
            pokemonInstance.toBase64String()
        } catch (e: IllegalStateException) {
            logger.error("Could not serialize Pokemon {}", pokemon, e)
            return CompletableFuture.completedFuture(false)
        }
        return store.save(NAMESPACE, "$playerUuid/$pokemon", payload).handle { _, error ->
            if (error != null) logger.error("Could not save Pokemon {}", pokemon, error)
            error == null
        }
    }

    /**
     * Loads a Pokemon saved with [saveToDatabaseAsync].
     *
     * @param playerUuid The owner of the Pokemon.
     * @param pokemon The UUID the Pokemon was stored under.
     * @return Completes on a background thread with the Pokemon, or null if there is none or loading failed.
     */
    fun loadFromDatabaseAsync(playerUuid: UUID, pokemon: UUID): CompletableFuture<Pokemon?> {
        val store = findStore() ?: return CompletableFuture.completedFuture(null)
        return store.load(NAMESPACE, "$playerUuid/$pokemon")
            .thenApplyAsync { it?.toPokemon() }
            .exceptionally { error ->
                logger.error("Could not load Pokemon {}", pokemon, error)
                null
            }
    }

    private fun findStore(): DataStore? {
        val store = ServiceManager.get(DataStore::class.java)
        if (store == null) logger.warn("No DataStore is registered, so Pokemon cannot be saved or loaded. Add the database module and call LuxDatabase.init.")
        return store
    }
}

fun Pokemon.setMetadata(key: String, value: String) { PokemonPersistenceBridge.setString(this, key, value) }
fun Pokemon.getMetadataString(key: String): String? = PokemonPersistenceBridge.getString(this, key)
fun Pokemon.hasMetadata(key: String): Boolean = PokemonPersistenceBridge.hasKey(this, key)