package com.novaco.luxapi.cobblemon.serialization

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonImplementation
import com.cobblemon.mod.common.pokemon.Pokemon
import net.minecraft.SharedConstants
import net.minecraft.core.RegistryAccess
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtAccounter
import net.minecraft.nbt.NbtIo
import net.minecraft.server.Bootstrap
import net.minecraft.server.MinecraftServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64

/**
 * Checks that a saved Pokemon keeps its data, and that unreadable data is never replaced by a random Pokemon.
 */
class PokemonSerializerTest {

    @BeforeEach
    fun setUp() {
        SharedConstants.tryDetectVersion()
        Bootstrap.bootStrap()
        val running = mock<MinecraftServer> { on { registryAccess() } doReturn RegistryAccess.EMPTY }
        Cobblemon.implementation = mock<CobblemonImplementation> { on { server() } doReturn running }
    }

    @Test
    fun `payload holds the data Cobblemon returns`() {
        val pokemon = mock<Pokemon> {
            on { saveToNBT(any(), any()) } doAnswer { call ->
                call.getArgument<CompoundTag>(1).copy().apply { putInt("Level", 57) }
            }
        }

        val bytes = Base64.getDecoder().decode(PokemonSerializer.serializeToBase64(pokemon))
        val tag = NbtIo.readCompressed(ByteArrayInputStream(bytes), NbtAccounter.unlimitedHeap())

        assertEquals(57, tag.getInt("Level"))
    }

    @Test
    fun `payload without Pokemon data loads as null`() {
        val output = ByteArrayOutputStream()
        NbtIo.writeCompressed(CompoundTag(), output)

        assertNull(PokemonSerializer.deserializeFromBase64(Base64.getEncoder().encodeToString(output.toByteArray())))
    }
}
