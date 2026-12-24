package com.novaco.luxapi.bukkit.player

import com.novaco.luxapi.commons.player.InventorySnapshot
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.UnsafeValues
import org.bukkit.World
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.PlayerInventory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.MockedStatic
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.UUID
import java.util.logging.Logger

class BukkitLuxPlayerTest {

    private val inventory: PlayerInventory = mock()
    private val native: Player = mock<Player>().also { whenever(it.inventory).thenReturn(inventory) }
    private val player = BukkitLuxPlayer(native)

    @Test
    fun `passes titles, sounds and commands on`() {
        val here = Location(null, 1.0, 2.0, 3.0)
        whenever(native.location).thenReturn(here)

        player.sendTitle("Ready", "Go", fadeIn = 1, stay = 2, fadeOut = 3)
        player.playSound("mypack:win", 0.5f, 2f)
        player.runCommand("/spawn")
        player.runCommand("home")

        verify(native).sendTitle("Ready", "Go", 1, 2, 3)
        verify(native).playSound(here, "mypack:win", 0.5f, 2f)
        verify(native).performCommand("spawn")
        verify(native).performCommand("home")
    }

    @Test
    fun `colors every text`() {
        player.sendMessage("&aHi & bye")
        player.sendTitle("&bReady", "&cGo", fadeIn = 1, stay = 2, fadeOut = 3)
        player.kick("&eBye")

        verify(native).sendMessage("§aHi & bye")
        verify(native).sendTitle("§bReady", "§cGo", 1, 2, 3)
        verify(native).kickPlayer("§eBye")
    }

    @Test
    fun `counts the empty main slots`() {
        val slots = arrayOfNulls<ItemStack>(36).also {
            it[0] = mock<ItemStack>().also { stack -> whenever(stack.type).thenReturn(Material.DIAMOND) }
            it[1] = mock<ItemStack>().also { stack -> whenever(stack.type).thenReturn(Material.AIR) }
        }
        whenever(inventory.storageContents).thenReturn(slots)

        assertEquals(35, player.freeSlots)
    }

    @Test
    fun `reads the location with the world id`() {
        val world = mock<World>()
        whenever(world.key).thenReturn(NamespacedKey.minecraft("the_nether"))
        whenever(native.world).thenReturn(world)
        whenever(native.location).thenReturn(Location(world, 1.0, 2.0, 3.0, 90f, 10f))

        val expected = com.novaco.luxapi.commons.player.Location("minecraft:the_nether", 1.0, 2.0, 3.0, 90f, 10f)
        assertEquals(expected, player.location)
    }

    @Test
    fun `teleports by world id or folder name`() = withBukkit { bukkit ->
        val nether = mock<World>().also { whenever(it.key).thenReturn(NamespacedKey.minecraft("the_nether")) }
        bukkit.`when`<Any> { Bukkit.getWorlds() }.thenReturn(listOf(nether))
        bukkit.`when`<Any> { Bukkit.getWorld("world_nether") }.thenReturn(nether)
        whenever(native.teleport(Location(nether, 1.0, 2.0, 3.0, 90f, 10f))).thenReturn(true)
        fun to(world: String) = com.novaco.luxapi.commons.player.Location(world, 1.0, 2.0, 3.0, 90f, 10f)

        assertTrue(player.teleport(to("minecraft:the_nether")))
        assertTrue(player.teleport(to("world_nether")))
        assertFalse(player.teleport(to("Missing World")))
    }

    @Test
    fun `restores saved items to their slots and refuses an item that no longer exists`() = withBukkit { bukkit ->
        val unsafe = mock<UnsafeValues>()
        whenever(unsafe.getMaterial(any(), any())).thenAnswer { Material.getMaterial(it.getArgument(0)) }
        bukkit.`when`<Any> { Bukkit.getUnsafe() }.thenReturn(unsafe)
        bukkit.`when`<Any> { Bukkit.getItemFactory() }.thenReturn(mock<org.bukkit.inventory.ItemFactory>())
        bukkit.`when`<Any> { Bukkit.getLogger() }.thenReturn(Logger.getAnonymousLogger())
        val saved = arrayOfNulls<ItemStack>(41).also {
            it[3] = ItemStack(Material.DIAMOND, 7)
            it[40] = ItemStack(Material.SHIELD)
        }
        whenever(inventory.contents).thenReturn(saved)

        val snapshot = player.saveInventory()
        player.restoreInventory(snapshot)

        val restored = argumentCaptor<Array<ItemStack?>>()
        verify(inventory).contents = restored.capture()
        assertEquals(listOf(3, 40), restored.firstValue.indices.filter { restored.firstValue[it] != null })
        assertEquals(Material.DIAMOND, restored.firstValue[3]?.type)
        assertEquals(7, restored.firstValue[3]?.amount)

        val gone = InventorySnapshot(snapshot.data.replace("DIAMOND", "GONE_ITEM"))
        assertThrows(IllegalArgumentException::class.java) { player.restoreInventory(gone) }
    }

    @Test
    fun `a player looked up while leaving is not found afterwards`() = withBukkit { bukkit ->
        val uuid = UUID.randomUUID()
        whenever(native.uniqueId).thenReturn(uuid)
        whenever(native.name).thenReturn("Steve")
        whenever(native.isOnline).thenReturn(true)
        bukkit.`when`<Any> { Bukkit.getPlayer(uuid) }.thenReturn(native)
        val manager = BukkitPlayerManager()
        val steve = manager.login(native)
        assertSame(steve, manager.getPlayer("steve"))

        manager.logout(uuid)
        assertSame(native, manager.getPlayer(uuid)?.parent)
        whenever(native.isOnline).thenReturn(false)
        bukkit.`when`<Any> { Bukkit.getPlayer(uuid) }.thenReturn(null)

        assertNull(manager.getPlayer(uuid))
        assertNull(manager.getPlayer("Steve"))
    }

    private fun withBukkit(test: (MockedStatic<Bukkit>) -> Unit) = mockStatic(Bukkit::class.java).use(test)

    @Test
    fun `restores an empty inventory`() {
        whenever(inventory.contents).thenReturn(arrayOfNulls<ItemStack>(41))

        player.restoreInventory(player.saveInventory())

        verify(native).closeInventory()
        verify(inventory).contents = arrayOfNulls<ItemStack>(41)
    }

    @Test
    fun `a damaged snapshot changes nothing`() {
        whenever(inventory.contents).thenReturn(arrayOfNulls<ItemStack>(41))

        val damaged = listOf(
            "", "H4sIAAAAAAAA", "slots: [0]", "slots: [0]\nitems: []", "slots: [0]\nitems: [null]",
            "slots: [0]\nitems: [stone]", "slots: [0\nitems: []"
        )
        damaged.forEach { data ->
            assertThrows(IllegalArgumentException::class.java, { player.restoreInventory(InventorySnapshot(data)) }, data)
        }

        verify(native, never()).closeInventory()
        verify(inventory, never()).contents = any()
    }
}
