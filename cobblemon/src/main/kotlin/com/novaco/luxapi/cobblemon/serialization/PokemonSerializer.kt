package com.novaco.luxapi.cobblemon.serialization

import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.util.server
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtAccounter
import net.minecraft.nbt.NbtIo
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import org.slf4j.LoggerFactory

/**
 * The ultimate backbone engine for converting complex Cobblemon Pokémon objects
 * into safe, database-friendly strings, and vice-versa.
 */
object PokemonSerializer {

    private val logger = LoggerFactory.getLogger(PokemonSerializer::class.java)

    /**
     * Serializes a [Pokemon] object into a highly compressed Base64 string.
     * Throws explicit errors if server registry state is detached.
     */
    fun serializeToBase64(pokemon: Pokemon): String {
        val registryAccess = server()?.registryAccess()
            ?: throw IllegalStateException("[LuxAPI] Server RegistryAccess is missing during serialization flow!")

        val tag = pokemon.saveToNBT(registryAccess, CompoundTag())

        val outputStream = ByteArrayOutputStream()
        NbtIo.writeCompressed(tag, outputStream)

        val bytes = outputStream.toByteArray()
        return Base64.getEncoder().encodeToString(bytes)
    }

    /**
     * Deserializes a Base64 string back into a fully functional [Pokemon] object.
     *
     * @return The Pokemon, or null if the data is empty, broken or cannot be read by Cobblemon.
     */
    fun deserializeFromBase64(base64: String): Pokemon? {
        return try {
            val registryAccess = server()?.registryAccess()
                ?: throw IllegalStateException("[LuxAPI] Server RegistryAccess is missing during deserialization flow!")

            val bytes = Base64.getDecoder().decode(base64)
            val inputStream = ByteArrayInputStream(bytes)

            val tag = NbtIo.readCompressed(inputStream, NbtAccounter.unlimitedHeap())

            Pokemon.loadFromNBT(registryAccess, tag)
        } catch (e: Exception) {
            logger.error("Failed to read a Pokemon from its saved data.", e)
            null
        }
    }
}