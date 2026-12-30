package com.novaco.luxapi.cobblemon.data

import com.cobblemon.mod.common.pokemon.Pokemon
import com.novaco.luxapi.commons.data.DataStore
import com.novaco.luxapi.commons.service.ServiceManager
import com.novaco.luxapi.testing.InMemoryDataStore
import net.minecraft.SharedConstants
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.util.UUID

/**
 * Checks that Pokemon are stored through [DataStore].
 */
class PokemonPersistenceBridgeTest {

    private val owner = UUID.randomUUID()
    private val id = UUID.randomUUID()

    @AfterEach
    fun tearDown() = ServiceManager.clear()

    @Test
    fun `reports failure when nothing can store data`() {
        assertFalse(PokemonPersistenceBridge.save(owner, id, mock()).join())
        assertNull(PokemonPersistenceBridge.load(owner, id).join())
    }

    @Test
    fun `missing, broken and unreadable data load as null`() {
        val store = InMemoryDataStore()
        ServiceManager.register(DataStore::class.java, store)
        assertNull(PokemonPersistenceBridge.load(owner, id).join())

        store.save("luxapi:pokemon", "$owner/$id", "not base64!")
        assertNull(PokemonPersistenceBridge.load(owner, id).join())

        ServiceManager.register(DataStore::class.java, InMemoryDataStore().apply { failure = IllegalStateException("offline") })
        assertNull(PokemonPersistenceBridge.load(owner, id).join())
    }

    @Test
    fun `a value that was never set reads as null`() {
        val pokemon = pokemonWithData()

        assertNull(PokemonPersistenceBridge.getString(pokemon, "key"))
        assertNull(PokemonPersistenceBridge.getInt(pokemon, "key"))
        assertNull(PokemonPersistenceBridge.getBooleanOrNull(pokemon, "key"))
    }

    @Test
    fun `a stored boolean is not mistaken for a missing one`() {
        val pokemon = pokemonWithData()

        PokemonPersistenceBridge.setBoolean(pokemon, "key", false)
        assertEquals(false, PokemonPersistenceBridge.getBooleanOrNull(pokemon, "key"))

        PokemonPersistenceBridge.setBoolean(pokemon, "key", true)
        assertEquals(true, PokemonPersistenceBridge.getBooleanOrNull(pokemon, "key"))
    }

    @Test
    @Suppress("DEPRECATION")
    fun `the old boolean getter still reads a missing value as false`() {
        val pokemon = pokemonWithData()
        assertFalse(PokemonPersistenceBridge.getBoolean(pokemon, "key"))

        PokemonPersistenceBridge.setBoolean(pokemon, "key", true)
        assertEquals(true, PokemonPersistenceBridge.getBoolean(pokemon, "key"))
    }

    private fun pokemonWithData(): Pokemon {
        val data = CompoundTag()
        return mock<Pokemon>().also { whenever(it.persistentData).thenReturn(data) }
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrap() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }
}
