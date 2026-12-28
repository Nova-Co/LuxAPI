package com.novaco.luxapi.commons.event.player

import com.novaco.luxapi.commons.chat.placeholder.PlaceholderManager
import com.novaco.luxapi.commons.event.LuxEvent
import com.novaco.luxapi.commons.player.LuxPlayer

/**
 * Triggered when a player sends a chat message.
 *
 * The server delivers the message itself, with its own format, as long as no listener changes
 * anything. Cancelling the event blocks the message. Changing [message], [format] or [recipients]
 * makes LuxAPI send [getRenderedMessage] to the recipients instead.
 *
 * @property player The player who wrote the message.
 * @property message The text as the player typed it. Placeholders in it are not resolved.
 * @property format The layout used when LuxAPI delivers the message. `%message%` stands for the text.
 * @property recipients The players who receive the message.
 */
class PlayerChatEvent(
    val player: LuxPlayer,
    var message: String,
    var format: String = "<%player_name%> %message%",
    val recipients: MutableSet<LuxPlayer>
) : LuxEvent {

    private val originalMessage = message
    private val originalFormat = format
    private val originalRecipients = recipients.toSet()

    var isCancelled: Boolean = false

    /**
     * True when a listener changed the message, the format or the recipients.
     */
    val isModified: Boolean
        get() = message != originalMessage || format != originalFormat || recipients != originalRecipients

    /**
     * Returns the text ready to send. Placeholders are resolved in the format only, and the player's
     * text is inserted as typed. Do not resolve placeholders in the result again.
     */
    fun getRenderedMessage(): String =
        format.split("%message%").joinToString(message) { PlaceholderManager.replace(player, it) }
}