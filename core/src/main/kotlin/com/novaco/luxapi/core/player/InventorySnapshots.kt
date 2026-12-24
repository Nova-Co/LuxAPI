package com.novaco.luxapi.core.player

import com.novaco.luxapi.commons.player.InventorySnapshot
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.NbtAccounter
import net.minecraft.nbt.NbtIo
import net.minecraft.nbt.Tag
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStack
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64

/**
 * Turns a native inventory into an [InventorySnapshot] and back, keeping every item component.
 */
internal object InventorySnapshots {

    private const val ITEMS = "Items"
    private const val SLOT = "Slot"
    private const val ARMOR_START = 100
    private const val OFFHAND_START = 150

    /**
     * Copies [inventory] into compressed text.
     */
    fun save(inventory: Inventory): InventorySnapshot {
        val root = CompoundTag().apply { put(ITEMS, inventory.save(ListTag())) }
        val bytes = ByteArrayOutputStream().also { NbtIo.writeCompressed(root, it) }.toByteArray()
        return InventorySnapshot(Base64.getEncoder().encodeToString(bytes))
    }

    /**
     * Reads [snapshot] and checks that every item in it still exists and fits [inventory], which is
     * not changed. The result is ready for [Inventory.load].
     *
     * @throws IllegalArgumentException If any part cannot be read.
     */
    fun read(inventory: Inventory, snapshot: InventorySnapshot): ListTag {
        val root = try {
            val bytes = Base64.getDecoder().decode(snapshot.data)
            NbtIo.readCompressed(ByteArrayInputStream(bytes), NbtAccounter.unlimitedHeap())
        } catch (exception: Exception) {
            throw IllegalArgumentException("The inventory snapshot is damaged or comes from another platform.", exception)
        }
        require(root.contains(ITEMS, Tag.TAG_LIST.toInt())) { "The inventory snapshot has no item list." }

        val items = root.getList(ITEMS, Tag.TAG_COMPOUND.toInt())
        val registries = inventory.player.registryAccess()
        for (index in items.indices) {
            val item = items.getCompound(index)
            val slot = item.getByte(SLOT).toInt() and 255
            require(slot in inventory.items.indices || slot - ARMOR_START in inventory.armor.indices ||
                slot - OFFHAND_START in inventory.offhand.indices) { "The inventory snapshot uses unknown slot $slot." }
            require(ItemStack.parse(registries, item).isPresent) {
                "The inventory snapshot has an unreadable item in slot $slot: ${item.getString("id")}"
            }
        }
        return items
    }
}
