package com.novaco.luxapi.cobblemon.gts

import com.novaco.luxapi.core.server.LuxServerManager
import net.minecraft.SharedConstants
import net.minecraft.core.HolderLookup
import net.minecraft.server.Bootstrap
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.datafix.DataFixers
import net.minecraft.world.level.storage.DimensionDataStorage
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File
import java.util.UUID

class TradeListingDataTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    @TempDir
    lateinit var world: File

    @TempDir
    lateinit var otherWorld: File

    @AfterEach
    fun stopServer() = LuxServerManager.clear()

    private fun startServer(folder: File): DimensionDataStorage {
        val storage = DimensionDataStorage(folder, DataFixers.getDataFixer(), mock<HolderLookup.Provider>())
        val level = mock<ServerLevel>()
        whenever(level.dataStorage).thenReturn(storage)
        val server = mock<MinecraftServer>()
        whenever(server.overworld()).thenReturn(level)
        LuxServerManager.init(server)
        return storage
    }

    private fun listing(data: String = "data") =
        TradeListing(sellerUuid = UUID.randomUUID(), sellerName = "Merchant", pokemonBase64 = data, price = 12.5)

    @Test
    fun `getActiveListings returns a snapshot in the order the listings were made`() {
        startServer(world)
        val made = List(20) { listing() }
        made.forEach { GlobalTradeManager.editListings()[it.listingId] = it }

        val listings = GlobalTradeManager.getActiveListings()
        assertEquals(made, listings)

        GlobalTradeManager.editListings().clear()
        assertEquals(made, listings)
        assertTrue(GlobalTradeManager.getActiveListings().isEmpty())
    }

    @Test
    fun `listings are the same after a restart`() {
        val storage = startServer(world)
        val made = List(20) { listing("data$it") } + listing("A".repeat(100_000))
        made.forEach { GlobalTradeManager.editListings()[it.listingId] = it }
        storage.save()

        startServer(world)

        assertEquals(made, GlobalTradeManager.getActiveListings())
    }

    @Test
    fun `a removed listing stays removed after a restart`() {
        val first = startServer(world)
        val kept = listing()
        val sold = listing()
        listOf(kept, sold).forEach { GlobalTradeManager.editListings()[it.listingId] = it }
        first.save()

        val second = startServer(world)
        GlobalTradeManager.editListings().remove(sold.listingId)
        second.save()
        startServer(world)

        assertEquals(listOf(kept), GlobalTradeManager.getActiveListings())
    }

    @Test
    fun `another world has its own listings`() {
        startServer(world)
        listing().let { GlobalTradeManager.editListings()[it.listingId] = it }

        startServer(otherWorld)

        assertTrue(GlobalTradeManager.getActiveListings().isEmpty())
    }
}
