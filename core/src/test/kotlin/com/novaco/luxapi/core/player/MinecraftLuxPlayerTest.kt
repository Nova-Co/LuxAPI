package com.novaco.luxapi.core.player

import com.novaco.luxapi.commons.player.InventorySnapshot
import com.novaco.luxapi.commons.player.Location
import net.minecraft.SharedConstants
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.core.RegistryAccess
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.NbtIo
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket
import net.minecraft.resources.ResourceKey
import net.minecraft.server.Bootstrap
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.network.ServerGamePacketListenerImpl
import net.minecraft.server.players.PlayerList
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundSource
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.Level
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mockito.doAnswer
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.UUID

class MinecraftLuxPlayerTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun initMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private class TestPlayer(player: ServerPlayer) : MinecraftLuxPlayer(player) {
        override fun hasPermission(permission: String) = false
    }

    private class TestManager(server: MinecraftServer) : MinecraftPlayerManager(server) {
        override fun wrap(player: ServerPlayer): MinecraftLuxPlayer = TestPlayer(player)
    }

    private val uuid = UUID.randomUUID()
    private val playerList = mock(PlayerList::class.java)
    private val server = mock(MinecraftServer::class.java).also { `when`(it.playerList).thenReturn(playerList) }
    private val connection = mock(ServerGamePacketListenerImpl::class.java)
    private val overworld = level(Level.OVERWORLD)
    private val nether = level(Level.NETHER)
    private val native = nativePlayer()
    private val player = TestPlayer(native)

    private fun level(key: ResourceKey<Level>): ServerLevel =
        mock(ServerLevel::class.java).also {
            `when`(it.dimension()).thenReturn(key)
            `when`(server.getLevel(key)).thenReturn(it)
        }

    private fun nativePlayer(): ServerPlayer = mock(ServerPlayer::class.java).also {
        ServerPlayer::class.java.getField("server").apply { isAccessible = true }.set(it, server)
        ServerPlayer::class.java.getField("connection").set(it, connection)
        `when`(it.uuid).thenReturn(uuid)
        `when`(it.scoreboardName).thenReturn("Steve")
        `when`(it.serverLevel()).thenReturn(overworld)
        `when`(it.registryAccess()).thenReturn(RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY))
        val inventory = Inventory(it)
        `when`(it.inventory).thenReturn(inventory)
    }

    private fun sentPackets(): List<Packet<*>> {
        val sent = mutableListOf<Packet<*>>()
        doAnswer { sent.add(it.getArgument(0)); null }.`when`(connection).send(any<Packet<*>>())
        return sent
    }

    @Test
    fun `switches to the new native player after a respawn`() {
        val respawned = nativePlayer()
        `when`(respawned.x).thenReturn(5.0)
        `when`(native.isRemoved).thenReturn(true)
        assertSame(native, player.parent)

        `when`(playerList.getPlayer(uuid)).thenReturn(respawned)

        assertSame(respawned, player.parent)
        assertEquals(5.0, player.position.x)
        player.sendMessage("hi")
        verify(respawned).sendSystemMessage(Component.literal("hi"))
        verify(native, never()).sendSystemMessage(any())
    }

    @Test
    fun `is offline after the connection closed`() {
        assertTrue(player.isOnline)
        `when`(native.hasDisconnected()).thenReturn(true)
        assertFalse(player.isOnline)
    }

    @Test
    fun `sends titles with their timing and the action bar`() {
        val sent = sentPackets()

        player.sendTitle("Ready", "Go")
        player.sendTitle("Ready", "Go", fadeIn = 1, stay = 2, fadeOut = 3)
        player.sendActionBar("+10")

        val timings = sent.filterIsInstance<ClientboundSetTitlesAnimationPacket>()
        assertEquals(listOf(listOf(10, 70, 20), listOf(1, 2, 3)), timings.map { listOf(it.fadeIn, it.stay, it.fadeOut) })
        assertEquals("Ready", sent.filterIsInstance<ClientboundSetTitleTextPacket>().last().text().string)
        assertEquals("Go", sent.filterIsInstance<ClientboundSetSubtitleTextPacket>().last().text().string)
        assertEquals("+10", sent.filterIsInstance<ClientboundSetActionBarTextPacket>().single().text().string)
    }

    @Test
    fun `colors every text`() {
        val sent = sentPackets()

        player.sendMessage("&aHi")
        player.sendTitle("&bReady", "&cGo")
        player.sendActionBar("&d+10")
        player.kick("&eBye")

        verify(native).sendSystemMessage(Component.literal("§aHi"))
        verify(connection).disconnect(Component.literal("§eBye"))
        assertEquals("§bReady", sent.filterIsInstance<ClientboundSetTitleTextPacket>().single().text().string)
        assertEquals("§cGo", sent.filterIsInstance<ClientboundSetSubtitleTextPacket>().single().text().string)
        assertEquals("§d+10", sent.filterIsInstance<ClientboundSetActionBarTextPacket>().single().text().string)
    }

    @Test
    fun `counts the empty main slots without armour and offhand`() {
        assertEquals(36, player.freeSlots)
        native.inventory.items[0] = ItemStack(Items.DIAMOND)
        native.inventory.items[35] = ItemStack(Items.DIAMOND)
        native.inventory.offhand[0] = ItemStack(Items.SHIELD)
        assertEquals(34, player.freeSlots)
    }

    @Test
    fun `plays a sound from a resource pack only for the player`() {
        val sound = ArgumentCaptor.forClass(SoundEvent::class.java)
        player.playSound("mypack:win", 0.5f, 2f)

        verify(native).playNotifySound(sound.capture(), eq(SoundSource.MASTER), eq(0.5f), eq(2f))
        assertEquals("mypack:win", sound.value.location.toString())
    }

    @Test
    fun `reads the location and teleports between worlds`() {
        `when`(native.x).thenReturn(1.5)
        assertEquals("minecraft:overworld", player.location.world)
        assertEquals(1.5, player.location.x)

        `when`(native.teleportTo(nether, 1.0, 2.0, 3.0, emptySet(), 90f, 10f)).thenAnswer {
            `when`(native.serverLevel()).thenReturn(nether)
            true
        }
        assertTrue(player.teleport(Location("minecraft:the_nether", 1.0, 2.0, 3.0, 90f, 10f)))
    }

    @Test
    fun `reports a teleport that did not happen`() {
        `when`(native.teleportTo(nether, 0.0, 0.0, 0.0, emptySet(), 0f, 0f)).thenReturn(true)

        assertFalse(player.teleport(Location("minecraft:the_nether", 0.0, 0.0, 0.0)))
        assertFalse(player.teleport(Location("mymod:missing", 0.0, 0.0, 0.0)))
        assertFalse(player.teleport(Location("not a world", 0.0, 0.0, 0.0)))
    }

    @Test
    fun `runs a command as the player`() {
        val commands = mock(Commands::class.java)
        val source = mock(CommandSourceStack::class.java)
        `when`(server.commands).thenReturn(commands)
        `when`(native.createCommandSourceStack()).thenReturn(source)

        player.runCommand("/spawn")

        verify(commands).performPrefixedCommand(source, "/spawn")
    }

    @Test
    fun `restores the saved inventory with item data and drops later items`() {
        val inventory = native.inventory
        val named = ItemStack(Items.DIAMOND, 7).apply { set(DataComponents.CUSTOM_NAME, Component.literal("ของรางวัล \"1\"")) }
        inventory.items[35] = named.copy()
        inventory.armor[3] = ItemStack(Items.IRON_HELMET)
        inventory.offhand[0] = ItemStack(Items.SHIELD)

        val snapshot = player.saveInventory()
        assertTrue(ItemStack.matches(named, inventory.items[35]))
        inventory.clearContent()
        inventory.items[0] = ItemStack(Items.DIRT)
        player.restoreInventory(InventorySnapshot(snapshot.data))

        assertTrue(inventory.items[0].isEmpty)
        assertTrue(ItemStack.matches(named, inventory.items[35]))
        assertTrue(inventory.armor[3].`is`(Items.IRON_HELMET))
        assertTrue(inventory.offhand[0].`is`(Items.SHIELD))
        verify(native).closeContainer()
    }

    @Test
    fun `a damaged snapshot changes nothing`() {
        fun snapshot(vararg items: Pair<Int, String>): InventorySnapshot {
            val list = ListTag()
            items.forEach { (slot, id) ->
                list.add(CompoundTag().apply { putByte("Slot", slot.toByte()); putString("id", id); putInt("count", 1) })
            }
            val bytes = ByteArrayOutputStream()
            NbtIo.writeCompressed(CompoundTag().apply { put("Items", list) }, bytes)
            return InventorySnapshot(Base64.getEncoder().encodeToString(bytes.toByteArray()))
        }
        native.inventory.items[0] = ItemStack(Items.DIRT)

        val damaged = listOf(
            InventorySnapshot(""),
            InventorySnapshot("slots: []"),
            InventorySnapshot(player.saveInventory().data.dropLast(12)),
            snapshot(1 to "minecraft:stone", 2 to "mymod:gone"),
            snapshot(60 to "minecraft:stone")
        )
        damaged.forEach { assertThrows(IllegalArgumentException::class.java) { player.restoreInventory(it) } }

        assertTrue(native.inventory.items[0].`is`(Items.DIRT))
        assertTrue(native.inventory.items[1].isEmpty)
        verify(native, never()).closeContainer()
    }

    @Test
    fun `tracks one player object from login to logout`() {
        val manager = TestManager(server)
        val steve = manager.login(native)

        assertSame(steve, manager.getPlayer(uuid))
        assertSame(steve, manager.getPlayer("steve"))

        manager.logout(uuid)
        assertNull(manager.getPlayer(uuid))
        assertNull(manager.getPlayer("Steve"))

        val rejoined = manager.login(nativePlayer())
        assertSame(rejoined, manager.getPlayer(uuid))
    }

    @Test
    fun `a lookup while the player leaves is not remembered`() {
        val manager = TestManager(server)
        manager.login(native)
        manager.logout(uuid)
        `when`(playerList.getPlayer(uuid)).thenReturn(native)
        assertNotNull(manager.getPlayer(uuid))

        `when`(playerList.getPlayer(uuid)).thenReturn(null)
        assertNull(manager.getPlayer(uuid))
    }
}
