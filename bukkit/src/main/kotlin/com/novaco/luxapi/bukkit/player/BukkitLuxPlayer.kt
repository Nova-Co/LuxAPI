package com.novaco.luxapi.bukkit.player

import com.novaco.luxapi.commons.extensions.colorize
import com.novaco.luxapi.commons.math.Vector3D
import com.novaco.luxapi.commons.player.InventorySnapshot
import com.novaco.luxapi.commons.player.Location
import com.novaco.luxapi.commons.player.LuxPlayer
import net.md_5.bungee.api.ChatMessageType
import net.md_5.bungee.api.chat.TextComponent
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.World
import org.bukkit.configuration.InvalidConfigurationException
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryType
import org.bukkit.inventory.ItemStack
import java.util.UUID

/**
 * Bukkit implementation of LuxPlayer wrapping a native [Player] instance.
 *
 * @param bukkitPlayer The target native Bukkit player.
 */
class BukkitLuxPlayer(private val bukkitPlayer: Player) : LuxPlayer {

    override val name: String
        get() = bukkitPlayer.name

    override val uniqueId: UUID
        get() = bukkitPlayer.uniqueId

    override val handle: Any
        get() = bukkitPlayer

    override val locale: String
        get() = bukkitPlayer.locale.toString()

    override val position: Vector3D
        get() = bukkitPlayer.location.let { Vector3D(it.x, it.y, it.z) }

    override val isOnline: Boolean
        get() = bukkitPlayer.isOnline

    override val hasOpenContainer: Boolean
        get() {
            val top = bukkitPlayer.openInventory.topInventory
            val type = top.type
            return type != InventoryType.CRAFTING && type != InventoryType.CREATIVE
        }

    override val location: Location
        get() = bukkitPlayer.location.let {
            Location(bukkitPlayer.world.key.toString(), it.x, it.y, it.z, it.yaw, it.pitch)
        }

    override val freeSlots: Int
        get() = bukkitPlayer.inventory.storageContents.count { it == null || it.type == Material.AIR }

    override fun sendMessage(message: String) {
        bukkitPlayer.sendMessage(message.colorize())
    }

    override fun hasPermission(permission: String): Boolean {
        return bukkitPlayer.hasPermission(permission)
    }

    override fun sendTitle(title: String, subtitle: String) {
        sendTitle(title, subtitle, 10, 70, 20)
    }

    override fun sendTitle(title: String, subtitle: String, fadeIn: Int, stay: Int, fadeOut: Int) {
        bukkitPlayer.sendTitle(title.colorize(), subtitle.colorize(), fadeIn, stay, fadeOut)
    }

    override fun sendActionBar(message: String) {
        bukkitPlayer.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacy(message.colorize()))
    }

    override fun playSound(id: String, volume: Float, pitch: Float) {
        bukkitPlayer.playSound(bukkitPlayer.location, id, volume, pitch)
    }

    override fun teleport(location: Location): Boolean {
        val world = findWorld(location.world) ?: return false
        return bukkitPlayer.teleport(
            org.bukkit.Location(world, location.x, location.y, location.z, location.yaw, location.pitch)
        )
    }

    override fun runCommand(command: String) {
        bukkitPlayer.performCommand(command.removePrefix("/"))
    }

    override fun closeInventory() {
        bukkitPlayer.closeInventory()
    }

    override fun saveInventory(): InventorySnapshot {
        val filled = bukkitPlayer.inventory.contents.withIndex().filter { (_, item) -> item != null && item.type != Material.AIR }
        val yaml = YamlConfiguration()
        yaml.set(SLOTS, filled.map { it.index })
        yaml.set(ITEMS, filled.map { it.value })
        return InventorySnapshot(yaml.saveToString())
    }

    override fun restoreInventory(snapshot: InventorySnapshot) {
        val contents = readContents(snapshot)
        bukkitPlayer.closeInventory()
        bukkitPlayer.inventory.contents = contents
    }

    override fun kick(reason: String) {
        bukkitPlayer.kickPlayer(reason.colorize())
    }

    private fun findWorld(id: String): World? {
        val key = NamespacedKey.fromString(id)
        return Bukkit.getWorlds().firstOrNull { key != null && it.key == key } ?: Bukkit.getWorld(id)
    }

    private fun readContents(snapshot: InventorySnapshot): Array<ItemStack?> {
        val yaml = YamlConfiguration()
        try {
            yaml.loadFromString(snapshot.data)
        } catch (exception: InvalidConfigurationException) {
            throw IllegalArgumentException("The inventory snapshot is damaged or comes from another platform.", exception)
        }
        val slots = yaml.getIntegerList(SLOTS)
        val items = yaml.getList(ITEMS)
        require(items != null && items.size == slots.size) { "The inventory snapshot has no complete item list." }

        val contents = arrayOfNulls<ItemStack>(bukkitPlayer.inventory.contents.size)
        slots.zip(items) { slot, item ->
            require(slot in contents.indices) { "The inventory snapshot uses unknown slot $slot." }
            contents[slot] = requireNotNull(item as? ItemStack) { "The inventory snapshot has an unreadable item in slot $slot." }
        }
        return contents
    }

    private companion object {
        const val SLOTS = "slots"
        const val ITEMS = "items"
    }
}
