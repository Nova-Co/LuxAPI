package com.novaco.luxapi.cobblemon.data

import com.novaco.luxapi.commons.data.DataStore
import com.novaco.luxapi.commons.service.ServiceManager
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import java.util.UUID
import java.util.concurrent.CompletableFuture

/**
 * Checks that Pokemon are stored through [DataStore].
 */
class PokemonPersistenceBridgeTest {

    private val owner = UUID.randomUUID()
    private val id = UUID.randomUUID()

    private class MemoryStore(private val failure: Throwable? = null) : DataStore {
        val saved = mutableMapOf<Pair<String, String>, String>()

        override fun load(namespace: String, key: String): CompletableFuture<String?> =
            if (failure != null) CompletableFuture.failedFuture(failure)
            else CompletableFuture.completedFuture(saved[namespace to key])

        override fun save(namespace: String, key: String, data: String): CompletableFuture<Void> {
            saved[namespace to key] = data
            return CompletableFuture.completedFuture(null)
        }
    }

    @AfterEach
    fun tearDown() = ServiceManager.clear()

    @Test
    fun `reports failure when nothing can store data`() {
        assertFalse(PokemonPersistenceBridge.saveToDatabaseAsync(owner, id, mock()).join())
        assertNull(PokemonPersistenceBridge.loadFromDatabaseAsync(owner, id).join())
    }

    @Test
    fun `missing, broken and unreadable data load as null`() {
        val store = MemoryStore()
        ServiceManager.register(DataStore::class.java, store)
        assertNull(PokemonPersistenceBridge.loadFromDatabaseAsync(owner, id).join())

        store.save("luxapi:pokemon", "$owner/$id", "not base64!")
        assertNull(PokemonPersistenceBridge.loadFromDatabaseAsync(owner, id).join())

        ServiceManager.register(DataStore::class.java, MemoryStore(IllegalStateException("offline")))
        assertNull(PokemonPersistenceBridge.loadFromDatabaseAsync(owner, id).join())
    }
}
