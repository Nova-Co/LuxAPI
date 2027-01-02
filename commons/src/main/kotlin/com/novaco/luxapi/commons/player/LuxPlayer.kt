package com.novaco.luxapi.commons.player

import com.novaco.luxapi.commons.command.sender.CommandSender
import com.novaco.luxapi.commons.i18n.LanguageManager
import com.novaco.luxapi.commons.math.Vector3D
import com.novaco.luxapi.commons.metadata.PlayerMetadataManager
import java.util.UUID

/**
 * Represents an online player in the server, wrapping the platform-specific player object.
 *
 * Messages, titles and sounds can be sent from any thread. Everything else must run on the main thread.
 *
 * Messages, titles, action bars and kick reasons understand colour codes such as `&a` and `&#FF8800`.
 */
interface LuxPlayer : CommandSender {

    override val uniqueId: UUID

    /**
     * The original platform-specific player object (e.g., ServerPlayer in Fabric/Forge).
     * We use [Any] here because the commons module doesn't know about Minecraft classes.
     * Read it again when needed instead of keeping it: the platform can replace the object, for
     * example after a respawn.
     *
     * Every implementation must override this. It only has a default so that classes which still
     * override [parent] keep working until 2.0.
     */
    @Suppress("DEPRECATION")
    val handle: Any
        get() = parent

    /**
     * Old name of [handle].
     */
    @Deprecated("Renamed.", ReplaceWith("handle"))
    val parent: Any
        get() = handle

    /**
     * The client language code of the player (e.g., "en_us", "th_th").
     * Supplied by the platform-specific implementation.
     */
    val locale: String

    /**
     * The player's current position in the world.
     */
    val position: Vector3D

    /**
     * Whether the player is still connected.
     */
    val isOnline: Boolean
        get() = unsupported("isOnline")

    /**
     * True if the player currently has a container screen open other than their own inventory.
     */
    val hasOpenContainer: Boolean
        get() = false

    /**
     * The world, coordinates and look direction of the player.
     */
    val location: Location
        get() = unsupported("location")

    /**
     * How many of the 36 main inventory slots, hotbar included, are empty.
     */
    val freeSlots: Int
        get() = unsupported("freeSlots")

    /**
     * Sends a title and subtitle to the player's screen.
     */
    fun sendTitle(title: String, subtitle: String)

    /**
     * Sends a title and subtitle with its own timing.
     *
     * @param fadeIn Ticks the title takes to appear.
     * @param stay Ticks the title stays on screen.
     * @param fadeOut Ticks the title takes to disappear.
     */
    fun sendTitle(title: String, subtitle: String, fadeIn: Int = 10, stay: Int = 70, fadeOut: Int = 20) {
        unsupported("sendTitle with timing")
    }

    /**
     * Shows a short message above the hotbar.
     */
    fun sendActionBar(message: String) {
        unsupported("sendActionBar")
    }

    /**
     * Plays a sound that only this player hears.
     *
     * @param id A sound id such as `minecraft:entity.player.levelup`, or one from a resource pack.
     * @param volume Above 1 the sound carries further instead of getting louder.
     * @param pitch From 0.5 (slow and low) to 2 (fast and high).
     */
    fun playSound(id: String, volume: Float = 1f, pitch: Float = 1f) {
        unsupported("playSound")
    }

    /**
     * Moves the player, also between worlds.
     *
     * @return False if the world does not exist or the teleport was cancelled.
     */
    fun teleport(location: Location): Boolean = unsupported("teleport")

    /**
     * Runs a command as this player, with the player's own permissions.
     *
     * @param command The command, with or without the leading slash.
     */
    fun runCommand(command: String) {
        unsupported("runCommand")
    }

    /**
     * Closes the screen the player has open. Items on the cursor go back to the inventory.
     */
    fun closeInventory() {
        unsupported("closeInventory")
    }

    /**
     * Copies the main slots, armour and offhand without changing them.
     * Items on the cursor or in a crafting grid are not part of the copy; call [closeInventory]
     * first to include them.
     */
    fun saveInventory(): InventorySnapshot = unsupported("saveInventory")

    /**
     * Closes the open screen and replaces the whole inventory with [snapshot].
     *
     * @throws IllegalArgumentException If the snapshot is damaged or comes from another platform.
     * The inventory is not changed in that case.
     */
    fun restoreInventory(snapshot: InventorySnapshot) {
        unsupported("restoreInventory")
    }

    /**
     * Disconnects the player from the server with a specific reason.
     */
    fun kick(reason: String)

    /**
     * Attaches temporary metadata to this player.
     * The data is automatically garbage collected upon logout.
     */
    fun setMetadata(key: String, value: Any) {
        PlayerMetadataManager.getContainer(this.uniqueId).set(key, value)
    }

    /**
     * Checks if this player has specific metadata.
     */
    fun hasMetadata(key: String): Boolean {
        return PlayerMetadataManager.getContainer(this.uniqueId).has(key)
    }

    /**
     * Removes specific metadata from this player.
     */
    fun removeMetadata(key: String) {
        PlayerMetadataManager.getContainer(this.uniqueId).remove(key)
    }

    /**
     * Retrieves metadata for this player, cast to a specific class.
     */
    fun <T> getMetadata(key: String, clazz: Class<T>): T? {
        return PlayerMetadataManager.getContainer(this.uniqueId).get(key, clazz)
    }
}

private fun LuxPlayer.unsupported(feature: String): Nothing =
    throw UnsupportedOperationException("${javaClass.name} does not support $feature.")

/**
 * Moves this player to where [other] is standing.
 *
 * @return False if the teleport was cancelled.
 */
fun LuxPlayer.teleport(other: LuxPlayer): Boolean = teleport(other.location)

/**
 * Reified extension for cleaner metadata retrieval.
 * Usage: val status = player.getMeta<String>("status")
 */
inline fun <reified T : Any> LuxPlayer.getMeta(key: String): T? {
    return getMetadata(key, T::class.java)
}

/**
 * Extension function to send a localized message directly to the player.
 *
 * @param key The message key from the language JSON file.
 * @param defaultText The fallback text if the translation key is missing.
 * @param params Optional local variables to inject into the message.
 */
fun LuxPlayer.sendTranslated(key: String, defaultText: String = key, params: Map<String, String> = emptyMap()) {
    val translatedText = LanguageManager.getTranslation(this, key, defaultText, params)
    this.sendMessage(translatedText)
}