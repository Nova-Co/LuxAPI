package com.novaco.luxapi.core.player

import com.novaco.luxapi.commons.math.Vector3D
import com.novaco.luxapi.commons.player.InventorySnapshot
import com.novaco.luxapi.commons.player.Location
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.core.effect.SoundUtils
import com.novaco.luxapi.core.inventory.InventoryUtils
import com.novaco.luxapi.core.text.TextUtils
import com.novaco.luxapi.core.title.TitleUtils
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvent
import java.util.UUID

/**
 * The [LuxPlayer] code shared by Fabric and NeoForge. A platform only adds its permission check.
 *
 * Minecraft replaces the native player on respawn. This wrapper then switches to the new one by
 * itself, so it can be kept for as long as the player is online.
 *
 * @param serverPlayer The native player to wrap.
 */
abstract class MinecraftLuxPlayer(serverPlayer: ServerPlayer) : LuxPlayer {

    @Volatile
    private var current: ServerPlayer = serverPlayer

    /**
     * The native player that is in the world now.
     */
    protected val serverPlayer: ServerPlayer
        get() {
            val known = current
            if (!known.isRemoved) return known
            val live = known.server.playerList.getPlayer(known.uuid) ?: return known
            current = live
            return live
        }

    override val name: String
        get() = serverPlayer.scoreboardName

    override val uniqueId: UUID
        get() = current.uuid

    override val handle: Any
        get() = serverPlayer

    override val locale: String
        get() = serverPlayer.clientInformation().language()

    override val position: Vector3D
        get() = serverPlayer.let { Vector3D(it.x, it.y, it.z) }

    override val isOnline: Boolean
        get() = !serverPlayer.hasDisconnected()

    override val hasOpenContainer: Boolean
        get() = serverPlayer.let { it.containerMenu !== it.inventoryMenu }

    override val location: Location
        get() = serverPlayer.let {
            Location(it.serverLevel().dimension().location().toString(), it.x, it.y, it.z, it.yRot, it.xRot)
        }

    override val freeSlots: Int
        get() = InventoryUtils.countFreeSlots(serverPlayer)

    /**
     * Switches to another native player object. Not needed after a respawn, which is handled already.
     */
    fun updateInstance(player: ServerPlayer) {
        current = player
    }

    override fun sendMessage(message: String) {
        serverPlayer.sendSystemMessage(TextUtils.format(message))
    }

    override fun sendTitle(title: String, subtitle: String) {
        sendTitle(title, subtitle, 10, 70, 20)
    }

    override fun sendTitle(title: String, subtitle: String, fadeIn: Int, stay: Int, fadeOut: Int) {
        TitleUtils.sendTitle(serverPlayer, TextUtils.format(title), TextUtils.format(subtitle), fadeIn, stay, fadeOut)
    }

    override fun sendActionBar(message: String) {
        TitleUtils.sendActionBar(serverPlayer, TextUtils.format(message))
    }

    override fun playSound(id: String, volume: Float, pitch: Float) {
        val sound = SoundEvent.createVariableRangeEvent(ResourceLocation.parse(id))
        SoundUtils.playFor(serverPlayer, sound, volume = volume, pitch = pitch)
    }

    override fun teleport(location: Location): Boolean {
        val player = serverPlayer
        val world = ResourceLocation.tryParse(location.world) ?: return false
        val level = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, world)) ?: return false
        val moved = player.teleportTo(level, location.x, location.y, location.z, emptySet(), location.yaw, location.pitch)
        return moved && player.serverLevel() === level
    }

    override fun runCommand(command: String) {
        val player = serverPlayer
        player.server.commands.performPrefixedCommand(player.createCommandSourceStack(), command)
    }

    override fun closeInventory() {
        serverPlayer.closeContainer()
    }

    override fun saveInventory(): InventorySnapshot = InventorySnapshots.save(serverPlayer.inventory)

    override fun restoreInventory(snapshot: InventorySnapshot) {
        val player = serverPlayer
        val items = InventorySnapshots.read(player.inventory, snapshot)
        player.closeContainer()
        player.inventory.load(items)
    }

    override fun kick(reason: String) {
        serverPlayer.connection.disconnect(TextUtils.format(reason))
    }
}
