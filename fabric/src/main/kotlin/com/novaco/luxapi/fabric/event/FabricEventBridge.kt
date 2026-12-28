package com.novaco.luxapi.fabric.event

import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.event.player.PlayerChatEvent
import com.novaco.luxapi.commons.event.player.PlayerJoinEvent
import com.novaco.luxapi.commons.event.player.PlayerQuitEvent
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.core.player.MinecraftPlayerManager
import com.novaco.luxapi.fabric.LuxFabricInitializer
import net.fabricmc.fabric.api.event.Event
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import java.util.UUID

/**
 * Acts as a bridge between native Fabric server events and the cross-platform LuxAPI EventBus.
 * Responsible for intercepting platform-specific packets and dispatching them as LuxEvents.
 */
object FabricEventBridge {

    private val CHAT_PHASE = ResourceLocation.fromNamespaceAndPath("luxapi", "chat")

    /**
     * Registers all native Fabric event listeners and translates them into LuxAPI events.
     * This includes player connection state changes and chat message interception.
     *
     * Join and quit events always run on the server thread, also when a player closes the game and
     * Fabric reports it from a network thread.
     *
     * Chat runs after the default phase, so messages that another mod blocks are never delivered. The
     * server delivers everything that no LuxAPI listener changed.
     */
    fun register() {
        ServerPlayConnectionEvents.JOIN.register { handler, _, _ ->
            LuxFabricInitializer.playerManager?.let { manager ->
                tracked(manager, handler.player.uuid)?.let { quit(manager, it) }
                val luxPlayer = manager.login(handler.player)
                EventBus.fire(PlayerJoinEvent(luxPlayer))
            }
        }

        ServerPlayConnectionEvents.DISCONNECT.register { handler, server ->
            val manager = LuxFabricInitializer.playerManager ?: return@register
            val leaving = tracked(manager, handler.player.uuid) ?: return@register
            server.execute { quit(manager, leaving) }
        }

        ServerMessageEvents.ALLOW_CHAT_MESSAGE.addPhaseOrdering(Event.DEFAULT_PHASE, CHAT_PHASE)
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register(CHAT_PHASE) { message, sender, _ ->
            val playerManager = LuxFabricInitializer.playerManager ?: return@register true
            val luxPlayer = playerManager.getPlayer(sender.uuid) ?: return@register true
            val rawMessage = message.signedContent()

            val recipients = sender.server.playerList.players.mapNotNull {
                playerManager.getPlayer(it.uuid)
            }.toMutableSet()

            val event = PlayerChatEvent(luxPlayer, rawMessage, recipients = recipients)
            EventBus.fire(event)

            if (event.isCancelled) {
                return@register false
            }
            if (!event.isModified) {
                return@register true
            }

            val component = Component.literal(event.getRenderedMessage())

            event.recipients.forEach { target ->
                val targetServerPlayer = target.parent as ServerPlayer
                targetServerPlayer.sendSystemMessage(component)
            }

            false
        }
    }

    /**
     * Sends the quit event for every player who is still tracked. Called when the server has stopped,
     * because it no longer runs queued tasks then.
     */
    internal fun quitAll(manager: MinecraftPlayerManager) =
        manager.getTrackedPlayers().forEach { quit(manager, it) }

    private fun tracked(manager: MinecraftPlayerManager, uuid: UUID): LuxPlayer? =
        manager.getTrackedPlayers().find { it.uniqueId == uuid }

    private fun quit(manager: MinecraftPlayerManager, player: LuxPlayer) {
        if (tracked(manager, player.uniqueId) !== player) return
        EventBus.fire(PlayerQuitEvent(player))
        manager.logout(player.uniqueId)
    }
}
