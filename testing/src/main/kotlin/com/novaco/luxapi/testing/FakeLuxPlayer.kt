package com.novaco.luxapi.testing

import com.novaco.luxapi.commons.math.Vector3D
import com.novaco.luxapi.commons.player.InventorySnapshot
import com.novaco.luxapi.commons.player.Location
import com.novaco.luxapi.commons.player.LuxPlayer
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

/**
 * A player without a server. It records everything sent to it, and tests can set the rest.
 *
 * Texts are recorded as they were sent, with color codes such as `&a` still in them.
 *
 * @param permissions The only permissions this player has.
 */
class FakeLuxPlayer @JvmOverloads constructor(
    override val name: String = "Steve",
    override val uniqueId: UUID = UUID.randomUUID(),
    permissions: Set<String> = emptySet(),
    override val locale: String = "en_us"
) : LuxPlayer {

    private val sentMessages = CopyOnWriteArrayList<String>()
    private val sentActionBars = CopyOnWriteArrayList<String>()
    private val sentTitles = CopyOnWriteArrayList<SentTitle>()
    private val playedSounds = CopyOnWriteArrayList<PlayedSound>()
    private val runCommands = CopyOnWriteArrayList<String>()

    internal var onKick: (() -> Unit)? = null

    /**
     * The chat messages this player received, oldest first.
     */
    val messages: List<String> get() = sentMessages

    /**
     * The action bar messages this player received, oldest first.
     */
    val actionBars: List<String> get() = sentActionBars

    /**
     * The titles this player was shown, oldest first.
     */
    val titles: List<SentTitle> get() = sentTitles

    /**
     * The sounds this player heard, oldest first.
     */
    val sounds: List<PlayedSound> get() = playedSounds

    /**
     * The commands run as this player, oldest first. They are only recorded, not executed.
     */
    val commands: List<String> get() = runCommands

    /**
     * Why this player was kicked, or null if they were not.
     */
    var kickReason: String? = null
        private set

    /**
     * The GUI this player has open, or null.
     */
    var screen: FakeScreen? = null
        internal set

    /**
     * The only permissions this player has.
     */
    @Volatile
    var permissions: Set<String> = permissions

    /**
     * The contents of the inventory as plain text, for tests that save and restore it.
     */
    var inventory: String = ""

    override var location: Location = Location("minecraft:overworld", 0.0, 64.0, 0.0)

    override var freeSlots: Int = 36

    override var isOnline: Boolean = true

    override val hasOpenContainer: Boolean get() = screen != null

    override val handle: Any get() = this

    override val position: Vector3D get() = location.position

    override fun hasPermission(permission: String): Boolean = permission in permissions

    override fun sendMessage(message: String) {
        sentMessages += message
    }

    override fun sendActionBar(message: String) {
        sentActionBars += message
    }

    override fun sendTitle(title: String, subtitle: String) = sendTitle(title, subtitle, 10, 70, 20)

    override fun sendTitle(title: String, subtitle: String, fadeIn: Int, stay: Int, fadeOut: Int) {
        sentTitles += SentTitle(title, subtitle, fadeIn, stay, fadeOut)
    }

    override fun playSound(id: String, volume: Float, pitch: Float) {
        playedSounds += PlayedSound(id, volume, pitch)
    }

    override fun runCommand(command: String) {
        runCommands += command
    }

    override fun teleport(location: Location): Boolean {
        this.location = location
        return true
    }

    override fun closeInventory() {
        val open = screen ?: return
        screen = null
        open.gui.viewerLeft(this)
    }

    override fun saveInventory(): InventorySnapshot = InventorySnapshot(inventory)

    override fun restoreInventory(snapshot: InventorySnapshot) {
        closeInventory()
        inventory = snapshot.data
    }

    override fun kick(reason: String) {
        kickReason = reason
        val leaveServer = onKick
        if (leaveServer != null) {
            leaveServer()
        } else {
            closeInventory()
            isOnline = false
        }
    }

    override fun toString(): String = "FakeLuxPlayer($name)"
}
